package io.qihai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated architectural & packaging audit for QiHai on SRE 5.0.0 + Habitrain Core 2.1.2.
 */
class QihaiAdaptationAuditTest {

    private static Path projectDir() {
        String prop = System.getProperty("qihai.projectDir");
        assertNotNull(prop, "qihai.projectDir system property must be set");
        return Path.of(prop);
    }

    private static Path releaseJarPath() {
        String prop = System.getProperty("qihai.jarPath");
        assertNotNull(prop, "qihai.jarPath system property must be set");
        Path jar = Path.of(prop);
        assertTrue(Files.isRegularFile(jar), "Release jar must exist: " + jar);
        return jar;
    }

    private static Set<String> loadDeclaredMixinInternalNames() throws IOException {
        Path mixinJsonPath = projectDir().resolve("src/main/resources/qihai.mixins.json");
        JsonObject root = JsonParser.parseString(Files.readString(mixinJsonPath, StandardCharsets.UTF_8))
                .getAsJsonObject();
        String pkg = root.get("package").getAsString().replace('.', '/');

        List<String> entries = new ArrayList<>();
        collectStringArray(root.getAsJsonArray("mixins"), entries);
        collectStringArray(root.getAsJsonArray("client"), entries);
        assertFalse(entries.isEmpty(), "qihai.mixins.json must declare mixins");

        Set<String> internalNames = new HashSet<>();
        for (String rel : entries) {
            internalNames.add(pkg + "/" + rel.replace('.', '/'));
        }
        return internalNames;
    }

    @Test
    void mixinsJsonHasValidTargetsAndZeroCorePrivateMixins() throws Exception {
        Set<String> declaredMixins = loadDeclaredMixinInternalNames();
        ClassLoader cl = QihaiAdaptationAuditTest.class.getClassLoader();
        for (String internalName : declaredMixins) {
            String fullName = internalName.replace('/', '.');
            String resource = internalName + ".class";
            try (InputStream in = cl.getResourceAsStream(resource)) {
                assertNotNull(in, "Declared mixin class missing from classpath: " + fullName);
                ClassNode cn = new ClassNode();
                new ClassReader(in).accept(cn, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG);
                AnnotationNode mixinAnn = findAnnotation(cn.invisibleAnnotations, "Lorg/spongepowered/asm/mixin/Mixin;");
                assertNotNull(mixinAnn, "Class in qihai.mixins.json must carry @Mixin: " + fullName);

                List<String> stringTargets = readStringListAnnotationValue(mixinAnn, "targets");
                for (String target : stringTargets) {
                    assertFalse(target.startsWith("com.habitrain.core."),
                            "QiHai must not target private habitrain_core internals: " + fullName + " -> " + target);
                    String targetRes = target.replace('.', '/') + ".class";
                    assertNotNull(cl.getResource(targetRes),
                            "String @Mixin target not found on SRE 5.0.0 / MC 1.21.1 classpath: " + fullName + " -> " + target);
                }
            }
        }
    }

    @Test
    void releaseJarDeclaresRequiredDependsEnforcesMixinPackagePurityAndRemapsDescriptors() throws Exception {
        Set<String> declaredMixins = loadDeclaredMixinInternalNames();

        try (JarFile jar = new JarFile(releaseJarPath().toFile())) {
            JarEntry modJsonEntry = jar.getJarEntry("fabric.mod.json");
            assertNotNull(modJsonEntry, "fabric.mod.json missing from release jar");
            try (InputStream in = jar.getInputStream(modJsonEntry)) {
                JsonObject modJson = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                        .getAsJsonObject();
                JsonObject depends = modJson.getAsJsonObject("depends");
                assertNotNull(depends, "Fabric Loader must be able to resolve QiHai dependencies");
                assertEquals(">=0.18.2", depends.get("fabricloader").getAsString());
                assertEquals("~1.21.1", depends.get("minecraft").getAsString());
                assertEquals(">=21", depends.get("java").getAsString());
                assertEquals("*", depends.get("fabric-api").getAsString());
                assertEquals(">=5.1.0", depends.get("starrailexpress").getAsString());
                assertEquals(">=2.2.0", depends.get("habitrain_core").getAsString());
                assertNotNull(jar.getEntry(modJson.get("accessWidener").getAsString()));
            }

            List<String> leaks = new ArrayList<>();
            List<String> strayMixinPackageClasses = new ArrayList<>();
            var enumEntries = jar.entries();
            while (enumEntries.hasMoreElements()) {
                JarEntry entry = enumEntries.nextElement();
                String name = entry.getName();
                assertFalse(name.startsWith("com/habitrain/"),
                        "Stale habitrain stub class leaked into release jar: " + name);
                if (name.startsWith("io/qihai/mixin/") && name.endsWith(".class")) {
                    String internalName = name.substring(0, name.length() - ".class".length());
                    int dollarIdx = internalName.indexOf('$');
                    String topOrDeclared = dollarIdx >= 0 ? internalName.substring(0, dollarIdx) : internalName;
                    if (!declaredMixins.contains(internalName) && !declaredMixins.contains(topOrDeclared)) {
                        strayMixinPackageClasses.add(internalName);
                    }
                    try (InputStream in = jar.getInputStream(entry)) {
                        ClassNode cn = new ClassNode();
                        new ClassReader(in).accept(cn, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG);
                        if (declaredMixins.contains(internalName)) {
                            assertNotNull(
                                    findAnnotation(cn.invisibleAnnotations, "Lorg/spongepowered/asm/mixin/Mixin;"),
                                    "Declared mixin in release jar missing @Mixin annotation: " + internalName);
                        }
                        scanMixinAnnotationsForUnremappedMojang(name, cn.invisibleAnnotations, leaks);
                        if (cn.methods != null) {
                            for (var m : cn.methods) {
                                scanMixinAnnotationsForUnremappedMojang(name + "#" + m.name, m.invisibleAnnotations, leaks);
                            }
                        }
                    }
                }
            }
            assertTrue(strayMixinPackageClasses.isEmpty(),
                    "Non-mixin classes found inside io.qihai.mixin package:\n" + String.join("\n", strayMixinPackageClasses));
            assertTrue(leaks.isEmpty(),
                    "Unremapped Mojang descriptors found in release Mixins:\n" + String.join("\n", leaks));
        }
    }

    @Test
    void compiledBytecodeHasZeroAwtReferencesAndZeroServerClientLeaks() throws Exception {
        Path mainClassesDir = projectDir().resolve("build/classes/java/main/io/qihai");
        assertTrue(Files.isDirectory(mainClassesDir), "Compiled classes directory must exist: " + mainClassesDir);

        List<String> clientLeaks = new ArrayList<>();
        List<String> awtLeaks = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(mainClassesDir)) {
            for (Path classFile : walk.filter(p -> p.toString().endsWith(".class")).toList()) {
                String rel = mainClassesDir.relativize(classFile).toString().replace('\\', '/');
                byte[] bytes = Files.readAllBytes(classFile);
                ClassNode cn = new ClassNode();
                new ClassReader(bytes).accept(cn, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG);
                boolean checkClientLeak = !rel.startsWith("client/")
                        && !rel.startsWith("mixin/client/")
                        && !isClientOnlyClass(cn);

                new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
                    @Override
                    public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
                        checkAwtDescriptor(rel + "." + name, descriptor, awtLeaks);
                        if (checkClientLeak) {
                            checkClientDescriptor(rel + "." + name, descriptor, clientLeaks);
                        }
                        return null;
                    }

                    @Override
                    public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                        String site = rel + "#" + name;
                        checkAwtDescriptor(site, descriptor, awtLeaks);
                        if (checkClientLeak) {
                            checkClientDescriptor(site, descriptor, clientLeaks);
                        }
                        return new MethodVisitor(Opcodes.ASM9) {
                            @Override
                            public void visitTypeInsn(int opcode, String type) {
                                checkAwtOwner(site, type, awtLeaks);
                                if (checkClientLeak) {
                                    checkClientOwner(site, type, clientLeaks);
                                }
                            }

                            @Override
                            public void visitFieldInsn(int opcode, String owner, String fieldName, String desc) {
                                checkAwtOwner(site, owner, awtLeaks);
                                checkAwtDescriptor(site, desc, awtLeaks);
                                if (checkClientLeak) {
                                    checkClientOwner(site, owner, clientLeaks);
                                    checkClientDescriptor(site, desc, clientLeaks);
                                }
                            }

                            @Override
                            public void visitMethodInsn(int opcode, String owner, String methodName, String desc, boolean isInterface) {
                                checkAwtOwner(site, owner, awtLeaks);
                                checkAwtDescriptor(site, desc, awtLeaks);
                                if (checkClientLeak) {
                                    checkClientOwner(site, owner, clientLeaks);
                                    checkClientDescriptor(site, desc, clientLeaks);
                                }
                            }
                        };
                    }
                }, ClassReader.SKIP_DEBUG);
            }
        }
        assertTrue(awtLeaks.isEmpty(),
                "Headless-unsafe java.awt references found in QiHai bytecode:\n" + String.join("\n", awtLeaks));
        assertTrue(clientLeaks.isEmpty(),
                "Client class references leaked into common/server bytecode:\n" + String.join("\n", clientLeaks));
    }

    @Test
    void sre500UpstreamExtensionPointsPresentOnClasspath() throws Exception {
        ClassLoader cl = QihaiAdaptationAuditTest.class.getClassLoader();
        assertClassHasMethods(cl, "io/wifi/starrailexpress/api/TargetSelectionFilter.class",
                Set.of("registerServerTargetBlocker", "registerProtectedRolePredicate", "registerClientUuidBlocker"));
        assertClassHasMethods(cl, "io/wifi/starrailexpress/api/ChargeableItemRegistry.class",
                Set.of("exclude", "isExcluded"));
        assertClassHasMethods(cl, "io/wifi/starrailexpress/PlayerJoinUtils.class", Set.of("registerSkipPredicate"));
        assertClassHasMethods(cl, "io/wifi/starrailexpress/event/RoleChangeGuard.class", Set.of("denial"));
        assertClassHasMethods(cl, "org/agmas/noellesroles/component/DeathPenaltyComponent.class",
                Set.of("registerSustainRule"));
        assertClassHasMethods(cl, "io/wifi/starrailexpress/api/data/RoleData.class",
                Set.of("writeServerSnapshot", "readServerSnapshot"));
        assertClassHasMethods(cl, "io/wifi/starrailexpress/cca/SRERoleDataPlayerComponent.class",
                Set.of("captureServerSnapshot", "restoreServerSnapshot"));
    }

    @Test
    void archiveAndAdminUseDifferentVisibilityRules() {
        String old = System.getProperty("qihai.experimental");
        try {
            for (boolean enabled : new boolean[] {false, true}) {
                System.setProperty("qihai.experimental", Boolean.toString(enabled));
                for (String path : List.of("goc_agent", "eleven_merchant")) {
                    var role = net.minecraft.resources.ResourceLocation.parse("qihai:" + path);
                    assertTrue(QihaiFeatureFlags.shouldHideUnfinishedRoleFromPlayers(role));
                    assertTrue(QihaiFeatureFlags.hideInCatalog(role, false));
                    assertEquals(!QihaiFeatureFlags.isExperimentalEnabled(), QihaiFeatureFlags.hideInCatalog(role, true));
                    assertFalse(QihaiFeatureFlags.hideInCatalog(net.minecraft.resources.ResourceLocation.parse("other:" + path), false));
                }
            }
        } finally {
            if (old == null) System.clearProperty("qihai.experimental");
            else System.setProperty("qihai.experimental", old);
        }
    }

    @Test
    void experimentalPlaceholdersDisabledByDefaultAndToggleableViaSystemProperty() {
        String prev = System.getProperty("qihai.experimental");
        try {
            System.clearProperty("qihai.experimental");
            assertFalse(QihaiFeatureFlags.isExperimentalEnabled(),
                    "Experimental placeholder roles/items must remain disabled by default");
            System.setProperty("qihai.experimental", "true");
            assertTrue(QihaiFeatureFlags.isExperimentalEnabled(),
                    "-Dqihai.experimental=true must enable experimental debugging");
        } finally {
            if (prev == null) {
                System.clearProperty("qihai.experimental");
            } else {
                System.setProperty("qihai.experimental", prev);
            }
        }
    }

    @Test
    void langFilesAndItemModelsAreCleanAndConsistent() throws IOException {
        Path langDir = projectDir().resolve("src/main/resources/assets/qihai/lang");
        for (String file : List.of("zh_cn.json", "en_us.json", "zh_tw.json")) {
            Path p = langDir.resolve(file);
            assertTrue(Files.isRegularFile(p), "Missing lang file: " + p);
            JsonObject obj = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(obj.has("category.qihai"), file + " missing category.qihai");
            assertTrue(obj.has("key.qihai.reload"), file + " missing key.qihai.reload");
        }

        Path itemModelsDir = projectDir().resolve("src/main/resources/assets/qihai/models/item");
        assertTrue(Files.isDirectory(itemModelsDir), "Item models directory must exist: " + itemModelsDir);
        try (Stream<Path> walk = Files.walk(itemModelsDir)) {
            for (Path modelPath : walk.filter(p -> p.toString().endsWith(".json")).toList()) {
                String raw = Files.readString(modelPath, StandardCharsets.UTF_8);
                JsonObject parsed = JsonParser.parseString(raw).getAsJsonObject();
                assertNotNull(parsed);
                assertFalse(raw.contains("trainmurdermystery:"),
                        "Broken legacy trainmurdermystery namespace in item model: " + modelPath.getFileName());
            }
        }
    }

    private static void assertClassHasMethods(ClassLoader cl, String resource, Set<String> expectedMethods) throws IOException {
        try (InputStream in = cl.getResourceAsStream(resource)) {
            assertNotNull(in, "Required upstream SRE 5.0.0 class missing from classpath: " + resource);
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG);
            Set<String> actualMethods = new HashSet<>();
            if (cn.methods != null) {
                for (var m : cn.methods) {
                    actualMethods.add(m.name);
                }
            }
            for (String expected : expectedMethods) {
                assertTrue(actualMethods.contains(expected),
                        resource + " missing expected upstream SPI method: " + expected);
            }
        }
    }

    private static void collectStringArray(JsonArray arr, List<String> out) {
        if (arr == null) return;
        for (JsonElement el : arr) {
            out.add(el.getAsString());
        }
    }

    private static AnnotationNode findAnnotation(List<AnnotationNode> annotations, String desc) {
        if (annotations == null) return null;
        for (AnnotationNode ann : annotations) {
            if (desc.equals(ann.desc)) return ann;
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static List<String> readStringListAnnotationValue(AnnotationNode ann, String key) {
        if (ann == null || ann.values == null) return List.of();
        for (int i = 0; i + 1 < ann.values.size(); i += 2) {
            if (key.equals(ann.values.get(i)) && ann.values.get(i + 1) instanceof List<?> list) {
                List<String> result = new ArrayList<>();
                for (Object o : list) {
                    if (o instanceof String s) result.add(s);
                }
                return result;
            }
        }
        return List.of();
    }

    private static void scanMixinAnnotationsForUnremappedMojang(String where, List<AnnotationNode> anns, List<String> leaks) {
        if (anns == null) return;
        for (AnnotationNode ann : anns) {
            scanObjectForMojang(where + "@" + ann.desc, ann.values, leaks);
        }
    }

    private static void scanObjectForMojang(String where, Object value, List<String> leaks) {
        if (value == null) return;
        if (value instanceof String s) {
            if (s.contains("Lnet/minecraft/world/")
                    || s.contains("Lnet/minecraft/server/")
                    || s.contains("Lnet/minecraft/client/")) {
                leaks.add(where + " -> " + s);
            }
        } else if (value instanceof List<?> list) {
            for (Object item : list) {
                scanObjectForMojang(where, item, leaks);
            }
        } else if (value instanceof AnnotationNode nested) {
            scanObjectForMojang(where, nested.values, leaks);
        }
    }

    private static boolean isClientOnlyClass(ClassNode cn) {
        return hasClientEnvironmentAnnotation(cn.invisibleAnnotations)
                || hasClientEnvironmentAnnotation(cn.visibleAnnotations);
    }

    private static boolean hasClientEnvironmentAnnotation(List<AnnotationNode> annotations) {
        if (annotations == null) return false;
        for (AnnotationNode ann : annotations) {
            if ("Lnet/fabricmc/api/Environment;".equals(ann.desc) && ann.values != null) {
                for (int i = 0; i + 1 < ann.values.size(); i += 2) {
                    if ("value".equals(ann.values.get(i)) && ann.values.get(i + 1) instanceof String[] enumVal) {
                        if (enumVal.length == 2 && "CLIENT".equals(enumVal[1])) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private static void checkAwtOwner(String where, String owner, List<String> violations) {
        if (owner != null && owner.startsWith("java/awt/")) {
            violations.add(where + " references java.awt class " + owner);
        }
    }

    private static void checkAwtDescriptor(String where, String desc, List<String> violations) {
        if (desc != null && desc.contains("Ljava/awt/")) {
            violations.add(where + " references java.awt type in descriptor " + desc);
        }
    }

    private static void checkClientOwner(String where, String owner, List<String> violations) {
        if (owner == null) return;
        if (owner.startsWith("net/minecraft/client/")
                || owner.startsWith("net/fabricmc/fabric/api/client/")
                || owner.startsWith("io/qihai/client/")
                || owner.startsWith("com/habitrain/core/client/")
                || owner.startsWith("io/wifi/starrailexpress/client/")
                || owner.startsWith("org/agmas/noellesroles/client/")) {
            violations.add(where + " references client class " + owner);
        }
    }

    private static void checkClientDescriptor(String where, String desc, List<String> violations) {
        if (desc == null) return;
        if (desc.contains("Lnet/minecraft/client/")
                || desc.contains("Lnet/fabricmc/fabric/api/client/")
                || desc.contains("Lio/qihai/client/")
                || desc.contains("Lcom/habitrain/core/client/")
                || desc.contains("Lio/wifi/starrailexpress/client/")
                || desc.contains("Lorg/agmas/noellesroles/client/")) {
            violations.add(where + " references client type in descriptor " + desc);
        }
    }
}
