package io.qihai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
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
import java.util.List;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated adaptation audit for QiHai on SRE 5.0.0 + Habitrain Core 2.1.2.
 */
class QihaiAdaptationAuditTest {

    private static final Set<String> FORBIDDEN_MOD_JSON_KEYS =
            Set.of("depends", "suggests", "recommends", "breaks", "conflicts");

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

    @Test
    void mixinsJsonHasValidTargetsAndZeroCorePrivateMixins() throws Exception {
        Path mixinJsonPath = projectDir().resolve("src/main/resources/qihai.mixins.json");
        JsonObject root = JsonParser.parseString(Files.readString(mixinJsonPath, StandardCharsets.UTF_8))
                .getAsJsonObject();
        String pkg = root.get("package").getAsString();

        List<String> entries = new ArrayList<>();
        collectStringArray(root.getAsJsonArray("mixins"), entries);
        collectStringArray(root.getAsJsonArray("client"), entries);
        assertFalse(entries.isEmpty(), "qihai.mixins.json must declare mixins");

        ClassLoader cl = QihaiAdaptationAuditTest.class.getClassLoader();
        for (String rel : entries) {
            String fullName = pkg + "." + rel;
            String resource = fullName.replace('.', '/') + ".class";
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
    void releaseJarStripsDependsExcludesCoreStubsAndRemapsAllMixinDescriptors() throws Exception {
        try (JarFile jar = new JarFile(releaseJarPath().toFile())) {
            JarEntry modJsonEntry = jar.getJarEntry("fabric.mod.json");
            assertNotNull(modJsonEntry, "fabric.mod.json missing from release jar");
            try (InputStream in = jar.getInputStream(modJsonEntry)) {
                JsonObject modJson = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                        .getAsJsonObject();
                for (String forbidden : FORBIDDEN_MOD_JSON_KEYS) {
                    assertFalse(modJson.has(forbidden),
                            "stripModDepends violated: fabric.mod.json still contains '" + forbidden + "'");
                }
            }

            List<String> leaks = new ArrayList<>();
            var enumEntries = jar.entries();
            while (enumEntries.hasMoreElements()) {
                JarEntry entry = enumEntries.nextElement();
                String name = entry.getName();
                assertFalse(name.startsWith("com/habitrain/"),
                        "Stale habitrain stub class leaked into release jar: " + name);
                if (name.startsWith("io/qihai/mixin/") && name.endsWith(".class")) {
                    try (InputStream in = jar.getInputStream(entry)) {
                        ClassNode cn = new ClassNode();
                        new ClassReader(in).accept(cn, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG);
                        scanMixinAnnotationsForUnremappedMojang(name, cn.invisibleAnnotations, leaks);
                        if (cn.methods != null) {
                            for (var m : cn.methods) {
                                scanMixinAnnotationsForUnremappedMojang(name + "#" + m.name, m.invisibleAnnotations, leaks);
                            }
                        }
                    }
                }
            }
            assertTrue(leaks.isEmpty(), "Unremapped Mojang descriptors found in release Mixins:\n" + String.join("\n", leaks));
        }
    }

    @Test
    void serverCommonClassesDoNotLeakClientClassReferences() throws Exception {
        Path mainClassesDir = projectDir().resolve("build/classes/java/main/io/qihai");
        assertTrue(Files.isDirectory(mainClassesDir), "Compiled classes directory must exist: " + mainClassesDir);

        List<String> violations = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(mainClassesDir)) {
            for (Path classFile : walk.filter(p -> p.toString().endsWith(".class")).toList()) {
                String rel = mainClassesDir.relativize(classFile).toString().replace('\\', '/');
                if (rel.startsWith("client/") || rel.startsWith("mixin/client/")) {
                    continue;
                }
                byte[] bytes = Files.readAllBytes(classFile);
                ClassNode cn = new ClassNode();
                new ClassReader(bytes).accept(cn, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG);
                if (isClientOnlyClass(cn)) {
                    continue;
                }
                new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
                    @Override
                    public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                        checkDescriptor(rel + "#" + name, descriptor, violations);
                        return new MethodVisitor(Opcodes.ASM9) {
                            @Override
                            public void visitTypeInsn(int opcode, String type) {
                                checkOwner(rel + "#" + name, type, violations);
                            }

                            @Override
                            public void visitFieldInsn(int opcode, String owner, String fieldName, String desc) {
                                checkOwner(rel + "#" + name, owner, violations);
                                checkDescriptor(rel + "#" + name, desc, violations);
                            }

                            @Override
                            public void visitMethodInsn(int opcode, String owner, String methodName, String desc, boolean isInterface) {
                                checkOwner(rel + "#" + name, owner, violations);
                                checkDescriptor(rel + "#" + name, desc, violations);
                            }
                        };
                    }
                }, ClassReader.SKIP_DEBUG);
            }
        }
        assertTrue(violations.isEmpty(), "Client class references leaked into common/server bytecode:\n" + String.join("\n", violations));
    }

    @Test
    void conspiratorAndMercenaryScreenInjectionPointsMatchSre500Bytecode() throws Exception {
        ClassLoader cl = QihaiAdaptationAuditTest.class.getClassLoader();
        try (InputStream in = cl.getResourceAsStream("org/agmas/noellesroles/client/screen/ConspiratorScreen.class")) {
            assertNotNull(in, "ConspiratorScreen missing from SRE 5.0.0 classpath");
            int[] removeIfCount = {0};
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                    if (!"initRoleSelection".equals(name)) return null;
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitMethodInsn(int opcode, String owner, String mName, String mDesc, boolean itf) {
                            if ("java/util/List".equals(owner) && "removeIf".equals(mName)) {
                                removeIfCount[0]++;
                            }
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG);
            assertEquals(2, removeIfCount[0],
                    "ConspiratorScreen#initRoleSelection List.removeIf count changed; update LastHopeConspiratorScreenMixin ordinal");
        }

        try (InputStream in = cl.getResourceAsStream("org/agmas/noellesroles/client/screen/MercenaryContractScreen.class")) {
            assertNotNull(in, "MercenaryContractScreen missing from SRE 5.0.0 classpath");
            int[] sortCount = {0};
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                    if (!"refreshPlayers".equals(name)) return null;
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitMethodInsn(int opcode, String owner, String mName, String mDesc, boolean itf) {
                            if ("java/util/List".equals(owner) && "sort".equals(mName)) {
                                sortCount[0]++;
                            }
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG);
            assertEquals(1, sortCount[0],
                    "MercenaryContractScreen#refreshPlayers List.sort count changed; update LastHopeAvatarSelectScreenMixin$Mercenary");
        }
    }

    @Test
    void langFilesAreValidJsonWithReloadKeybindKeys() throws IOException {
        Path langDir = projectDir().resolve("src/main/resources/assets/qihai/lang");
        for (String file : List.of("zh_cn.json", "en_us.json", "zh_tw.json")) {
            Path p = langDir.resolve(file);
            assertTrue(Files.isRegularFile(p), "Missing lang file: " + p);
            JsonObject obj = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(obj.has("category.qihai"), file + " missing category.qihai");
            assertTrue(obj.has("key.qihai.reload"), file + " missing key.qihai.reload");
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

    private static void checkOwner(String where, String owner, List<String> violations) {
        if (owner == null) return;
        if (owner.startsWith("net/minecraft/client/")
                || owner.startsWith("io/wifi/starrailexpress/client/")
                || owner.startsWith("org/agmas/noellesroles/client/")) {
            violations.add(where + " references client class " + owner);
        }
    }

    private static void checkDescriptor(String where, String desc, List<String> violations) {
        if (desc == null) return;
        if (desc.contains("Lnet/minecraft/client/")
                || desc.contains("Lio/wifi/starrailexpress/client/")
                || desc.contains("Lorg/agmas/noellesroles/client/")) {
            violations.add(where + " references client type in descriptor " + desc);
        }
    }
}
