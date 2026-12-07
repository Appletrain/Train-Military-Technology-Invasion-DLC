const fs = require('fs');
const path = require('path');

const SRC = 'd:/下载/24138/qbz191-2 (1) - Converted.bbmodel';
const OUT_DIR = 'd:/下载/24138/苹果列车/daima/qihai/src/main/resources/assets/qihai';
const TEX_PATH = path.join(OUT_DIR, 'textures/item/mechanical_rifle.png');
const MODEL_PATH = path.join(OUT_DIR, 'models/item/mechanical_rifle.json');

const data = JSON.parse(fs.readFileSync(SRC, 'utf8'));
const TEX_W = data.resolution.width || 256;
const TEX_H = data.resolution.height || 256;

// --- extract texture ---
const tex = (data.textures || [])[0];
if (!tex || !tex.source) throw new Error('No embedded texture');
const m = /^data:image\/png;base64,(.+)$/s.exec(tex.source);
if (!m) throw new Error('Texture not base64 png');
fs.mkdirSync(path.dirname(TEX_PATH), { recursive: true });
fs.writeFileSync(TEX_PATH, Buffer.from(m[1], 'base64'));
console.log('Wrote texture', TEX_PATH, fs.statSync(TEX_PATH).size);

// --- math helpers ---
function matIdentity() {
  return [1,0,0,0, 0,1,0,0, 0,0,1,0, 0,0,0,1];
}
function matMul(a, b) {
  const o = new Array(16);
  for (let c = 0; c < 4; c++) {
    for (let r = 0; r < 4; r++) {
      o[c*4+r] = a[r]*b[c*4] + a[4+r]*b[c*4+1] + a[8+r]*b[c*4+2] + a[12+r]*b[c*4+3];
    }
  }
  return o;
}
function matTranslate(x,y,z) {
  const m = matIdentity();
  m[12]=x; m[13]=y; m[14]=z;
  return m;
}
function matRotateAxis(axis, deg) {
  const rad = deg * Math.PI / 180;
  const c = Math.cos(rad), s = Math.sin(rad);
  if (axis === 0) { // X
    return [1,0,0,0, 0,c,s,0, 0,-s,c,0, 0,0,0,1];
  }
  if (axis === 1) { // Y
    return [c,0,-s,0, 0,1,0,0, s,0,c,0, 0,0,0,1];
  }
  // Z
  return [c,s,0,0, -s,c,0,0, 0,0,1,0, 0,0,0,1];
}
/** Blockbench: rotate around origin — T(o) * R * T(-o) */
function matRotateAround(origin, rotation) {
  // BB applies rotations in order X, Y, Z (degrees)
  let m = matTranslate(origin[0], origin[1], origin[2]);
  if (rotation[0]) m = matMul(m, matRotateAxis(0, rotation[0]));
  if (rotation[1]) m = matMul(m, matRotateAxis(1, rotation[1]));
  if (rotation[2]) m = matMul(m, matRotateAxis(2, rotation[2]));
  m = matMul(m, matTranslate(-origin[0], -origin[1], -origin[2]));
  return m;
}
function transformPoint(m, p) {
  const x=p[0], y=p[1], z=p[2];
  return [
    m[0]*x + m[4]*y + m[8]*z + m[12],
    m[1]*x + m[5]*y + m[9]*z + m[13],
    m[2]*x + m[6]*y + m[10]*z + m[14]
  ];
}

// --- hierarchy ---
const groupByUuid = new Map();
for (const g of data.groups || []) groupByUuid.set(g.uuid, g);

const parentOf = new Map(); // uuid -> parent group uuid | null
function walkOutliner(nodes, parentUuid) {
  for (const node of nodes || []) {
    if (typeof node === 'string') {
      parentOf.set(node, parentUuid);
    } else if (node && node.uuid) {
      parentOf.set(node.uuid, parentUuid);
      walkOutliner(node.children, node.uuid);
    }
  }
}
walkOutliner(data.outliner, null);

function groupChain(elementUuid) {
  const chain = [];
  let cur = parentOf.get(elementUuid);
  while (cur) {
    const g = groupByUuid.get(cur);
    if (g) chain.push(g);
    cur = parentOf.get(cur);
  }
  return chain.reverse(); // root -> leaf
}

function worldMatrixForElement(el) {
  let m = matIdentity();
  for (const g of groupChain(el.uuid)) {
    if (g.export === false) continue;
    const origin = g.origin || [0,0,0];
    const rot = g.rotation || [0,0,0];
    if (rot[0] || rot[1] || rot[2]) {
      m = matMul(m, matRotateAround(origin, rot));
    }
  }
  // element local rotation around its origin
  const eOrigin = el.origin || [0,0,0];
  const eRot = el.rotation || [0,0,0];
  if (eRot[0] || eRot[1] || eRot[2]) {
    m = matMul(m, matRotateAround(eOrigin, eRot));
  }
  return m;
}

const ALLOWED = [-45, -22.5, 0, 22.5, 45];
function snapAngle(v) {
  let best = 0, bestD = Infinity;
  for (const a of ALLOWED) {
    const d = Math.abs(v - a);
    if (d < bestD) { bestD = d; best = a; }
  }
  // also try wrapping outside range by clamping intent
  return best;
}

/** Decompose approx single-axis rotation from matrix for Java model */
function approxJavaRotation(m, origin) {
  // Extract rotation by seeing how basis transforms; prefer dominant axis
  // Transform basis vectors
  const ox = origin[0], oy = origin[1], oz = origin[2];
  // Use matrix without translation relative to origin:
  // For simplicity, take euler from local element rotation composed — 
  // instead: compare rotated X/Y/Z unit axes
  const x1 = transformPoint(m, [ox+1, oy, oz]);
  const y1 = transformPoint(m, [ox, oy+1, oz]);
  const z1 = transformPoint(m, [ox, oy, oz+1]);
  const o1 = transformPoint(m, [ox, oy, oz]);
  const X = [x1[0]-o1[0], x1[1]-o1[1], x1[2]-o1[2]];
  const Y = [y1[0]-o1[0], y1[1]-o1[1], y1[2]-o1[2]];
  const Z = [z1[0]-o1[0], z1[1]-o1[1], z1[2]-o1[2]];

  // If nearly identity, no rotation
  function near(a,b,eps=0.02){ return Math.abs(a-b)<eps; }
  if (near(X[0],1)&&near(X[1],0)&&near(X[2],0)&&near(Y[0],0)&&near(Y[1],1)&&near(Y[2],0)) {
    return null;
  }

  // Measure angles for single-axis candidates
  // X-axis rotation: Y->Z plane
  const angX = Math.atan2(Y[2], Y[1]) * 180 / Math.PI;
  // Y-axis rotation
  const angY = Math.atan2(X[2], X[0]) * 180 / Math.PI;
  // Z-axis rotation
  const angZ = Math.atan2(X[1], X[0]) * 180 / Math.PI;

  const candidates = [
    { axis: 'x', angle: angX, err: Math.hypot(X[1], X[2]) + Math.abs(Y[0]) + Math.abs(Z[0]) },
    { axis: 'y', angle: angY, err: Math.hypot(Y[0], Y[2]) + Math.abs(X[1]) + Math.abs(Z[1]) },
    { axis: 'z', angle: angZ, err: Math.hypot(Z[0], Z[1]) + Math.abs(X[2]) + Math.abs(Y[2]) }
  ];
  candidates.sort((a,b)=>a.err-b.err);
  const best = candidates[0];
  const snapped = snapAngle(best.angle);
  if (Math.abs(snapped) < 0.01) return null;
  return { angle: snapped, axis: best.axis, origin: o1 };
}

function round3(n) { return Math.round(n * 1000) / 1000; }
function uvConvert(uv) {
  // pixel coords -> 0..16 space
  return [
    round3(uv[0] * 16 / TEX_W),
    round3(uv[1] * 16 / TEX_H),
    round3(uv[2] * 16 / TEX_W),
    round3(uv[3] * 16 / TEX_H)
  ];
}

function convertElement(el) {
  if (el.export === false) return null;
  const m = worldMatrixForElement(el);
  const from = el.from, to = el.to;
  // 8 corners in local (unrotated element space) — element rotation already in m
  // Actually: from/to are axis-aligned in element local space BEFORE element rotation.
  // worldMatrix includes element rotation, so transform corners of AABB.
  const corners = [];
  for (const x of [from[0], to[0]])
    for (const y of [from[1], to[1]])
      for (const z of [from[2], to[2]])
        corners.push(transformPoint(m, [x,y,z]));

  // For Java we need from/to + optional single-axis rotation.
  // Strategy: use transformed origin; keep local size via inverse approximation:
  // Better strategy used by many converters when baking:
  // Keep local from/to relative to origin, apply only parent group bake into from/to/origin,
  // and keep element rotation if java-valid.

  // Simpler robust approach for visual fidelity with group bake:
  // Compute world-space AABB of corners as from/to WITHOUT rotation.
  // This fattens rotated cubes but always displays something.
  // IMPROVED: if final rotation approx is single-axis valid, use local size at world origin.

  const rot = approxJavaRotation(m, el.origin || [
    (from[0]+to[0])/2, (from[1]+to[1])/2, (from[2]+to[2])/2
  ]);

  let outFrom, outTo, outRot;
  if (rot) {
    // Inverse-rotate corners around rot.origin by -angle to get AABB in rotated frame
    const inv = matRotateAround(rot.origin, {
      x: rot.axis==='x' ? -rot.angle : 0,
      y: rot.axis==='y' ? -rot.angle : 0,
      z: rot.axis==='z' ? -rot.angle : 0
    }[rot.axis] !== undefined
      ? (rot.axis==='x' ? [-rot.angle,0,0] : rot.axis==='y' ? [0,-rot.angle,0] : [0,0,-rot.angle])
      : [0,0,0]);
    // fix: build properly
  }
  // redo cleanly:
  let useRot = rot;
  if (useRot) {
    const neg = [0,0,0];
    if (useRot.axis==='x') neg[0]=-useRot.angle;
    if (useRot.axis==='y') neg[1]=-useRot.angle;
    if (useRot.axis==='z') neg[2]=-useRot.angle;
    const invM = matRotateAround(useRot.origin, neg);
    const localCorners = corners.map(c => transformPoint(invM, c));
    let min=[Infinity,Infinity,Infinity], max=[-Infinity,-Infinity,-Infinity];
    for (const c of localCorners) {
      for (let i=0;i<3;i++){ min[i]=Math.min(min[i],c[i]); max[i]=Math.max(max[i],c[i]); }
    }
    outFrom = min; outTo = max;
    outRot = { angle: useRot.angle, axis: useRot.axis, origin: useRot.origin.map(round3) };
  } else {
    let min=[Infinity,Infinity,Infinity], max=[-Infinity,-Infinity,-Infinity];
    for (const c of corners) {
      for (let i=0;i<3;i++){ min[i]=Math.min(min[i],c[i]); max[i]=Math.max(max[i],c[i]); }
    }
    outFrom = min; outTo = max;
    outRot = null;
  }

  const faces = {};
  const faceNames = ['north','east','south','west','up','down'];
  for (const fname of faceNames) {
    const f = (el.faces || {})[fname];
    if (!f || f.texture === null || f.texture === undefined) continue;
    const face = { uv: uvConvert(f.uv), texture: '#0' };
    if (f.rotation) face.rotation = f.rotation;
    faces[fname] = face;
  }
  if (Object.keys(faces).length === 0) return null;

  const out = {
    from: outFrom.map(round3),
    to: outTo.map(round3),
    faces
  };
  if (outRot) {
    out.rotation = { angle: outRot.angle, axis: outRot.axis, origin: outRot.origin };
  }
  // skip degenerate
  if (out.from[0]===out.to[0] && out.from[1]===out.to[1] && out.from[2]===out.to[2]) return null;
  return out;
}

// Actually rewrite convertElement more carefully - the approx from full matrix after transforming corners is messy.
// Prefer: bake ONLY parent groups into from/to/origin, keep element rotation if valid else snap.

function bakeParentsOnly(el) {
  let m = matIdentity();
  for (const g of groupChain(el.uuid)) {
    const origin = g.origin || [0,0,0];
    const rot = g.rotation || [0,0,0];
    if (rot[0] || rot[1] || rot[2]) {
      m = matMul(m, matRotateAround(origin, rot));
    }
  }
  return m;
}

function convertElementV2(el) {
  if (el.export === false) return null;
  const parentM = bakeParentsOnly(el);
  const from = el.from, to = el.to;
  const origin = el.origin || [(from[0]+to[0])/2,(from[1]+to[1])/2,(from[2]+to[2])/2];
  const eRot = el.rotation || [0,0,0];

  // Transform from, to, origin by parent matrix (as points)
  // For a rotated parent, the AABB from/to can't just transform two corners — transform all 8 then if we also keep child rot it gets hard.
  // Full bake: transform 8 corners with parent*elementRot, then fit java rotation.

  const fullM = (() => {
    let m = parentM;
    if (eRot[0]||eRot[1]||eRot[2]) m = matMul(m, matRotateAround(origin, eRot));
    return m;
  })();

  const corners = [];
  for (const x of [from[0], to[0]])
    for (const y of [from[1], to[1]])
      for (const z of [from[2], to[2]])
        corners.push(transformPoint(fullM, [x,y,z]));

  const worldOrigin = transformPoint(fullM, origin);

  // Determine if element+parent compose to single-axis rotation of the cube's local axes
  // Local edges from from->to
  const size = [Math.abs(to[0]-from[0]), Math.abs(to[1]-from[1]), Math.abs(to[2]-from[2])];

  // Try keeping snapped element-only rotation and parent-baked AABB without element rot in matrix
  const parentOnlyCorners = [];
  for (const x of [from[0], to[0]])
    for (const y of [from[1], to[1]])
      for (const z of [from[2], to[2]])
        parentOnlyCorners.push(transformPoint(parentM, [x,y,z]));
  const worldOriginParent = transformPoint(parentM, origin);

  // Check if parent matrix is identity-ish
  function isIdentity(m) {
    const id = matIdentity();
    for (let i=0;i<16;i++) if (Math.abs(m[i]-id[i])>1e-4) return false;
    return true;
  }

  let outFrom, outTo, outRot = null;

  const nz = [0,1,2].filter(i => Math.abs(eRot[i]) > 0.01);
  const allowedSet = new Set(ALLOWED);
  function isAllowed(v) {
    for (const a of ALLOWED) if (Math.abs(v-a)<0.05) return a;
    return null;
  }

  if (isIdentity(parentM) && nz.length <= 1) {
    // Classic case: no parent rot
    outFrom = from.slice();
    outTo = to.slice();
    if (nz.length === 1) {
      const axis = ['x','y','z'][nz[0]];
      let ang = isAllowed(eRot[nz[0]]);
      if (ang === null) ang = snapAngle(eRot[nz[0]]);
      if (Math.abs(ang) > 0.01) {
        outRot = { angle: ang, axis, origin: origin.map(round3) };
      }
    }
  } else {
    // Bake everything into world AABB (lossy for angled cubes) — OR try fit
    const fit = approxJavaRotation(fullM, origin);
    if (fit && Math.abs(fit.angle) > 0.01) {
      const neg = [0,0,0];
      if (fit.axis==='x') neg[0]=-fit.angle;
      else if (fit.axis==='y') neg[1]=-fit.angle;
      else neg[2]=-fit.angle;
      const invM = matRotateAround(fit.origin, neg);
      const local = corners.map(c => transformPoint(invM, c));
      let min=[Infinity,Infinity,Infinity], max=[-Infinity,-Infinity,-Infinity];
      for (const c of local) for (let i=0;i<3;i++){ min[i]=Math.min(min[i],c[i]); max[i]=Math.max(max[i],c[i]); }
      outFrom = min; outTo = max;
      outRot = { angle: fit.angle, axis: fit.axis, origin: fit.origin.map(round3) };
    } else {
      let min=[Infinity,Infinity,Infinity], max=[-Infinity,-Infinity,-Infinity];
      for (const c of corners) for (let i=0;i<3;i++){ min[i]=Math.min(min[i],c[i]); max[i]=Math.max(max[i],c[i]); }
      outFrom = min; outTo = max;
    }
  }

  // Ensure from < to per axis
  for (let i=0;i<3;i++) {
    if (outFrom[i] > outTo[i]) { const t=outFrom[i]; outFrom[i]=outTo[i]; outTo[i]=t; }
  }

  const faces = {};
  for (const fname of ['north','east','south','west','up','down']) {
    const f = (el.faces || {})[fname];
    if (!f || f.texture === null || f.texture === undefined) continue;
    const face = { uv: uvConvert(f.uv), texture: '#0' };
    if (f.rotation) face.rotation = f.rotation;
    faces[fname] = face;
  }
  if (!Object.keys(faces).length) return null;

  const out = {
    from: outFrom.map(round3),
    to: outTo.map(round3),
    faces
  };
  if (outRot) out.rotation = outRot;
  if (Math.abs(out.from[0]-out.to[0])<1e-4 && Math.abs(out.from[1]-out.to[1])<1e-4 && Math.abs(out.from[2]-out.to[2])<1e-4) return null;
  return out;
}

const elements = [];
let failed = 0;
for (const el of data.elements) {
  try {
    const c = convertElementV2(el);
    if (c) elements.push(c); else failed++;
  } catch (e) {
    failed++;
  }
}
console.log('converted', elements.length, 'skipped', failed);

const model = {
  format_version: '1.21.1',
  credit: 'Converted from qbz191-2 (1) - Converted.bbmodel (Blockbench)',
  texture_size: [TEX_W, TEX_H],
  textures: {
    '0': 'qihai:item/mechanical_rifle',
    particle: 'qihai:item/mechanical_rifle'
  },
  elements,
  display: {
    thirdperson_righthand: {
      rotation: [5.25, -7.87, -1.28],
      translation: [0.75, 1.1, -2.1],
      scale: [0.45, 0.45, 0.45]
    },
    thirdperson_lefthand: {
      rotation: [0, 0, -55],
      translation: [0, 0.6, -0.6],
      scale: [0.45, 0.45, 0.45]
    },
    firstperson_righthand: {
      rotation: [0, -10, 0],
      translation: [-3.75, 4.5, 2.5],
      scale: [0.55, 0.55, 0.55]
    },
    firstperson_lefthand: {
      rotation: [0, -10, 0],
      translation: [1, 3, 1],
      scale: [0.55, 0.55, 0.55]
    },
    ground: {
      translation: [0, 3, 0],
      scale: [0.35, 0.35, 0.35]
    },
    gui: {
      rotation: [30, -135, 0],
      translation: [0, 0, 0],
      scale: [0.4, 0.4, 0.4]
    },
    head: {
      translation: [0, 9, -17.5]
    },
    fixed: {
      rotation: [0, 90, 0],
      scale: [0.45, 0.45, 0.45]
    }
  }
};

fs.mkdirSync(path.dirname(MODEL_PATH), { recursive: true });
fs.writeFileSync(MODEL_PATH, JSON.stringify(model));
console.log('Wrote model', MODEL_PATH, 'bytes', fs.statSync(MODEL_PATH).size);
