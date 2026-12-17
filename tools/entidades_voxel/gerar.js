// Gera modelos GeckoLib/Blockbench (.geo.json + .animation.json + texturas) das 7 entidades,
// feitos de cubos pequenos, a partir das formas em formas_mod.js.
// Uso: node gerar_voxel.js <pasta_saida> [tamanho_do_cubo]
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const { ENT, SH, field, bounds } = require(path.join(__dirname, 'formas.js'));
const OUT = process.argv[2] || 'saida';
const CELL = +(process.argv[3] || 1.25);
fs.mkdirSync(OUT, { recursive: true });

// ---------- PNG simples ----------
function crc32(b) { let c, t = crc32.t; if (!t) { t = crc32.t = []; for (let n = 0; n < 256; n++) { c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; t[n] = c >>> 0; } } c = 0xffffffff; for (const x of b) c = t[(c ^ x) & 255] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; }
function png(w, h, rgba) {
  const chunk = (type, data) => { const len = Buffer.alloc(4); len.writeUInt32BE(data.length); const td = Buffer.concat([Buffer.from(type), data]); const crc = Buffer.alloc(4); crc.writeUInt32BE(crc32(td)); return Buffer.concat([len, td, crc]); };
  const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6;
  const raw = Buffer.alloc((w * 4 + 1) * h); for (let y = 0; y < h; y++) { raw[y * (w * 4 + 1)] = 0; rgba.copy(raw, y * (w * 4 + 1) + 1, y * w * 4, (y + 1) * w * 4); }
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
}
const hex = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)];
const mixc = (a, b, t) => a.map((v, i) => Math.round(v + (b[i] - v) * t));
const fract = x => x - Math.floor(x);
const hash = (x, y, z) => fract(Math.sin(x * 127.1 + y * 311.7 + z * 74.7) * 43758.5453);

// ---------- desenho da pele: devolve 0..7 (0 = sulco escuro, 7 = brilho da escama) ----------
function pele(tipo, x, y, z) {
  switch (tipo) {
    case 'scale': { const r = 3.2, row = Math.floor(z / r), ox = (row % 2) * r * .5; const fx = fract((y + ox) / r), fz = fract(z / r); const d = Math.hypot(fx - .5, (fz - .2) * 1.2); return d > .52 ? 1 : d < .22 ? 6 : 4; }
    case 'ornate': { const b = fract(z / 7); if (b < .14) return 1; const sw = Math.sin(x * .45 + z * .3) * Math.cos(y * .4 - z * .2); return Math.abs(sw) < .12 ? 2 : b > .75 ? 6 : 4; }
    case 'muscle': { const s = Math.sin(y * .7 + Math.sin(z * .25) * 2 + x * .15); return s > .8 ? 6 : s < -.75 ? 1 : 3 + (hash(Math.floor(x / 2), Math.floor(y / 2), Math.floor(z / 2)) > .7 ? 1 : 0); }
    case 'snake': { const b = fract(y / 3.6 + z / 9); if (b < .18) return 1; return hash(Math.floor(x / 2.5), Math.floor(y / 2.5), Math.floor(z / 2.5)) > .8 ? 2 : b > .7 ? 6 : 4; }
    case 'feather': { const row = Math.floor(y / 4), ox = (row % 2) * 3; const fx = fract((x + z + ox) / 6), fy = fract(y / 4); if (fy < .15) return 1; return fx < .12 ? 2 : fy > .7 ? 6 : 4; }
    case 'glossy': { const r = 9, row = Math.floor(y / r), ox = (row % 2) * r / 2; const cx = fract((z + ox) / r) - .5, cy = fract(y / r) - .5; const d = Math.hypot(cx, cy); return (d > .3 && d < .38) || d < .08 ? 2 : 5; }
    case 'bone': { const g = fract((x * .3 + z * .7) / 4); return g < .12 ? 2 : hash(Math.floor(x), Math.floor(y), Math.floor(z)) > .85 ? 7 : 5; }
  }
  return 4;
}

// ---------- ossos de cada entidade (regra por posição) ----------
const OSSOS = {
  ion: {
    ossos: [['root', null, [0, 0, 0]], ['body', 'root', [0, 60, 0]], ['head', 'body', [0, 60, -26]], ['tail_1', 'body', [0, 60, 30]], ['tail_2', 'tail_1', [0, 61, 70]], ['tail_3', 'tail_2', [0, 64, 110]], ['fin_dorsal', 'body', [0, 82, -10]], ['fin_l', 'body', [13, 52, -26]], ['fin_r', 'body', [-13, 52, -26]], ['fin_ventral', 'body', [0, 38, 6]]],
    regra(x, y, z) { if (z < -26) return 'head'; if (z > 30 && y > 20) return z > 110 ? 'tail_3' : z > 70 ? 'tail_2' : 'tail_1'; if (y > 84) return 'fin_dorsal'; if (Math.abs(x) > 15 && y < 56) return x > 0 ? 'fin_l' : 'fin_r'; if (y < 34) return 'fin_ventral'; return 'body'; }
  },
  parallax: {
    ossos: [['root', null, [0, 0, 0]], ['body', 'root', [0, 50, 0]], ['head', 'body', [0, 48, -50]], ['jaw', 'head', [0, 36, -66]], ['wing_l', 'body', [10, 62, -4]], ['wing_r', 'body', [-10, 62, -4]], ['leg_fl', 'body', [14, 48, -30]], ['leg_fr', 'body', [-14, 48, -30]], ['leg_bl', 'body', [14, 48, 24]], ['leg_br', 'body', [-14, 48, 24]], ['tail_1', 'body', [0, 54, 34]], ['tail_2', 'tail_1', [0, 51, 72]], ['tail_3', 'tail_2', [0, 54, 106]]],
    regra(x, y, z) { if (Math.abs(x) > 12 && y > 58) return x > 0 ? 'wing_l' : 'wing_r'; if (Math.abs(x) > 13 && y < 46) return (z < -8 ? 'leg_f' : 'leg_b') + (x > 0 ? 'l' : 'r'); if (z < -50) return y < 36.5 && z < -64 ? 'jaw' : 'head'; if (z > 34) return z > 106 ? 'tail_3' : z > 72 ? 'tail_2' : 'tail_1'; return 'body'; }
  },
  acougueiro: {
    ossos: [['root', null, [0, 0, 0]], ['body', 'root', [0, 60, 0]], ['head', 'body', [0, 52, -44]], ['jaw', 'head', [0, 32, -60]], ['leg_fl', 'body', [22, 52, -36]], ['leg_fr', 'body', [-22, 52, -36]], ['leg_bl', 'body', [18, 50, 38]], ['leg_br', 'body', [-18, 50, 38]], ['tail', 'body', [0, 60, 58]]],
    regra(x, y, z) { if (Math.abs(x) > 12 && y < 34) return (z < 0 ? 'leg_f' : 'leg_b') + (x > 0 ? 'l' : 'r'); if (z < -46) return y < 31 && z > -78 && Math.abs(x) < 15 && z < -54 ? 'jaw' : 'head'; if (z > 58) return 'tail'; return 'body'; }
  },
  ofidiano: {
    ossos: [['root', null, [0, 0, 0]], ['body', 'root', [0, 20, 0]], ['coil_l', 'body', [-20, 14, 20]], ['coil_r', 'body', [30, 30, 10]], ['neck', 'body', [10, 56, -18]], ['head', 'neck', [0, 64, -52]], ['jaw', 'head', [0, 58, -64]]],
    regra(x, y, z) { if (z < -52) return y < 58.5 && z < -62 ? 'jaw' : 'head'; if (y > 55 && z < -14) return 'neck'; if (x < -25) return 'coil_l'; if (x > 25) return 'coil_r'; return 'body'; }
  },
  adara: {
    ossos: [['root', null, [0, 0, 0]], ['body', 'root', [0, 80, 0]], ['neck', 'body', [0, 102, -2]], ['head', 'neck', [0, 126, -7]], ['wing_l', 'body', [12, 98, 0]], ['wing_r', 'body', [-12, 98, 0]], ['leg_l', 'body', [7, 64, 2]], ['leg_r', 'body', [-7, 64, 2]], ['tail', 'body', [0, 58, 6]]],
    regra(x, y, z) { if (Math.abs(x) > 14 && y > 40) return x > 0 ? 'wing_l' : 'wing_r'; if (y > 124) return 'head'; if (y > 102 && Math.abs(x) < 10) return 'neck'; if (y < 62 && z < 5 && Math.abs(x) > 3 && y > 16) return x > 0 ? 'leg_l' : 'leg_r'; if (y < 58) return 'tail'; return 'body'; }
  },
  proselito: {
    ossos: [['root', null, [0, 0, 0]], ['body', 'root', [0, 70, 0]], ['head', 'body', [0, 72, -22]], ['arm_l', 'head', [8, 54, -40]], ['arm_r', 'head', [-8, 54, -40]], ...[0, 1, 2, 3, 4, 5, 6, 7].map(i => { const a = i / 8 * 6.283 + .2; return ['tentacle_' + (i + 1), 'body', [Math.cos(a) * 12, 56, -6 + Math.sin(a) * 9.6]]; })],
    regra(x, y, z) { if (z < -48 && y < 56 && Math.abs(x) > 5) return x > 0 ? 'arm_l' : 'arm_r'; if (y < 57) { let a = Math.atan2((z + 6) / .8, x) - .2; a = ((a % 6.283) + 6.283) % 6.283; return 'tentacle_' + (Math.round(a / (6.283 / 8)) % 8 + 1); } if (z < -22) return 'head'; return 'body'; }
  },
  predador: {
    ossos: [['root', null, [0, 0, 0]], ['body', 'root', [0, 80, 0]], ['head', 'body', [0, 76, -44]], ['jaw', 'head', [0, 66, -62]], ['arm_l', 'body', [10, 76, -22]], ['arm_r', 'body', [-10, 76, -22]], ['leg_l', 'body', [12, 72, 40]], ['leg_r', 'body', [-12, 72, 40]], ['tail_1', 'body', [0, 76, 50]], ['tail_2', 'tail_1', [0, 86, 96]], ['tail_3', 'tail_2', [0, 104, 136]]],
    regra(x, y, z) { if (Math.abs(x) > 9 && z < -20 && y < 77) return x > 0 ? 'arm_l' : 'arm_r'; if (Math.abs(x) > 9 && z > 18 && y < 73) return x > 0 ? 'leg_l' : 'leg_r'; if (z < -44) return y < 68 && z < -64 ? 'jaw' : 'head'; if (z > 50) return z > 136 ? 'tail_3' : z > 96 ? 'tail_2' : 'tail_1'; return 'body'; }
  },
};

// ---------- animações (rotação dos ossos em graus) ----------
function animacoes(id) {
  const sw = (n, amp, ax, len, fase = 0) => { const k = {}; for (let i = 0; i <= 8; i++) { const t = +(len * i / 8).toFixed(3); const v = +(Math.sin(i / 8 * 6.2832 + fase) * amp).toFixed(2); k[t.toFixed(2)] = ax == 0 ? [v, 0, 0] : ax == 1 ? [0, v, 0] : [0, 0, v]; } return { rotation: k }; };
  const golpe = (ax, amp, len) => { const k = {}; k['0.0'] = [0, 0, 0]; k[(len * .3).toFixed(2)] = ax == 0 ? [amp, 0, 0] : [0, amp, 0]; k[len.toFixed(2)] = [0, 0, 0]; return { rotation: k }; };
  const B = { idle: {}, fly: {}, atk: {} };
  const o = OSSOS[id].ossos.map(b => b[0]);
  for (const b of o) {
    if (b.startsWith('tail')) { const n = +(b.split('_')[1] || 1); B.idle[b] = sw(n, 6, 1, 2.4, n * .8); B.fly[b] = sw(n, 14, 1, 1.2, n * .8); }
    if (b.startsWith('coil')) { B.idle[b] = sw(1, 2, 1, 2.4, b == 'coil_l' ? 0 : 2); B.fly[b] = sw(1, 5, 1, 1.2); }
    if (b.startsWith('wing')) { const s = b.endsWith('_l') ? 1 : -1; B.idle[b] = sw(1, 6 * s, 2, 2.4); B.fly[b] = sw(1, 26 * s, 2, id == 'parallax' ? .3 : 1.2); }
    if (b.startsWith('fin')) { B.idle[b] = sw(1, 8, b == 'fin_dorsal' || b == 'fin_ventral' ? 1 : 2, 2.4); B.fly[b] = sw(1, 16, 1, 1.2); }
    if (b.startsWith('tentacle') || b.startsWith('arm')) { const n = +(b.split('_')[1]) || 2; B.idle[b] = sw(1, 10, 0, 2.4, n); B.fly[b] = sw(1, 22, 0, 1.2, n); }
    if (b.startsWith('leg')) { B.fly[b] = sw(1, 12, 0, 1.2, b.endsWith('l') ? 0 : 3.14); }
    if (b == 'head') { B.idle[b] = sw(1, 3, 0, 2.4); B.atk[b] = golpe(0, id == 'acougueiro' ? 22 : -14, .7); }
    if (b == 'jaw') { B.atk[b] = golpe(0, 24, .7); B.idle[b] = sw(1, 3, 0, 2.4); }
    if (b == 'neck') { B.idle[b] = sw(1, 4, 1, 2.4); B.atk[b] = golpe(0, -26, .7); }
    if (b == 'body') { B.idle[b] = sw(1, 1.5, 0, 2.4); }
  }
  for (const b of o) if (b.startsWith('arm') || b.startsWith('leg_f') || b.startsWith('tentacle')) B.atk[b] = golpe(0, -30, .7);
  return { format_version: '1.8.0', animations: {
    'misc.idle': { loop: true, animation_length: 2.4, bones: B.idle },
    'move.fly': { loop: true, animation_length: 1.2, bones: B.fly },
    'attack.strike': { animation_length: 0.7, bones: B.atk },
  }, geckolib_format_version: 2 };
}

// ---------- voxelização ----------
function gerar(E) {
  const sh = SH[E.id](), P = sh.p, B = P.map(bounds);
  let mn = [1e9, 1e9, 1e9], mxx = [-1e9, -1e9, -1e9];
  for (const [lo, hi] of B) for (let i = 0; i < 3; i++) { mn[i] = Math.min(mn[i], lo[i]); mxx[i] = Math.max(mxx[i], hi[i]); }
  mn = mn.map(v => Math.floor(v / CELL) * CELL - CELL); mxx = mxx.map(v => v + CELL);
  const nx = Math.ceil((mxx[0] - mn[0]) / CELL), ny = Math.ceil((mxx[1] - mn[1]) / CELL), nz = Math.ceil((mxx[2] - mn[2]) / CELL);
  const id = (i, j, k) => i + nx * (j + ny * k);
  const solid = new Uint8Array(nx * ny * nz);
  const PB = P.map((p, n) => [p, B[n]]);
  for (let k = 0; k < nz; k++) { const z = mn[2] + (k + .5) * CELL; const Pz = PB.filter(([p, b]) => z > b[0][2] - 10 && z < b[1][2] + 10);
    for (let j = 0; j < ny; j++) { const y = mn[1] + (j + .5) * CELL; const Py = Pz.filter(([p, b]) => y > b[0][1] - 10 && y < b[1][1] + 10).map(q => q[0]); if (!Py.length) continue;
      for (let i = 0; i < nx; i++) if (field(Py, mn[0] + (i + .5) * CELL, y, z) < 0) solid[id(i, j, k)] = 1; } }
  // cor de cada cubo: 0..7 pele, 8..9 brilho; o interior fica com a cor base (4) para juntar cubos
  const base = hex(E.base), dark = hex(E.dark), cor = hex(E.cor);
  const pal = []; for (let i = 0; i < 8; i++) pal.push(i < 4 ? mixc(dark, base, i / 4 + .1) : mixc(base, mixc(base, cor, .7), (i - 4) / 3));
  pal.push(mixc(cor, [255, 255, 255], .35), [255, 255, 255]);
  const glowAt = (x, y, z) => { let g = 0; for (const [gx, gy, gz, r] of sh.g) { const d = Math.hypot(x - gx, y - gy, z - gz); if (d < r * 1.25) g = Math.max(g, d < r * .6 ? 2 : 1); } return g; };
  const regra = OSSOS[E.id].regra, nomes = OSSOS[E.id].ossos.map(b => b[0]);
  const col = new Uint8Array(nx * ny * nz), bone = new Uint8Array(nx * ny * nz);
  for (let k = 0; k < nz; k++) for (let j = 0; j < ny; j++) for (let i = 0; i < nx; i++) { const n = id(i, j, k); if (!solid[n]) continue;
    const x = mn[0] + (i + .5) * CELL, y = mn[1] + (j + .5) * CELL, z = mn[2] + (k + .5) * CELL;
    const surf = i == 0 || j == 0 || k == 0 || i == nx - 1 || j == ny - 1 || k == nz - 1 || !solid[n - 1] || !solid[n + 1] || !solid[n - nx] || !solid[n + nx] || !solid[n - nx * ny] || !solid[n + nx * ny];
    const g = surf ? glowAt(x, y, z) : 0;
    col[n] = g ? 7 + g : surf ? pele(E.pele, x, y, z) : 4;
    bone[n] = Math.max(0, nomes.indexOf(regra(x, y, z)));
  }
  // junta cubos iguais em caixas maiores (mesma cor e mesmo osso)
  const used = new Uint8Array(nx * ny * nz), cubos = [];
  const ok = (i, j, k, c, b) => { const n = id(i, j, k); return solid[n] && !used[n] && col[n] == c && bone[n] == b; };
  for (let k = 0; k < nz; k++) for (let j = 0; j < ny; j++) for (let i = 0; i < nx; i++) { const n = id(i, j, k); if (!solid[n] || used[n]) continue;
    const c = col[n], b = bone[n]; let w = 1, h = 1, d = 1;
    while (i + w < nx && ok(i + w, j, k, c, b)) w++;
    grow: while (j + h < ny) { for (let a = 0; a < w; a++) if (!ok(i + a, j + h, k, c, b)) break grow; h++; }
    grow2: while (k + d < nz) { for (let bb = 0; bb < h; bb++) for (let a = 0; a < w; a++) if (!ok(i + a, j + bb, k + d, c, b)) break grow2; d++; }
    for (let dz = 0; dz < d; dz++) for (let dy = 0; dy < h; dy++) for (let dx = 0; dx < w; dx++) used[id(i + dx, j + dy, k + dz)] = 1;
    // esconde caixas totalmente internas (nenhuma face aparece)
    cubos.push({ i, j, k, w, h, d, c, b });
  }
  // remove caixas que não tocam o vazio (não aparecem)
  const vis = cubos.filter(q => { for (let dz = -1; dz <= q.d; dz++) for (let dy = -1; dy <= q.h; dy++) for (let dx = -1; dx <= q.w; dx++) { const inside = dx >= 0 && dx < q.w && dy >= 0 && dy < q.h && dz >= 0 && dz < q.d; if (inside) continue; const edges = (dx < 0 || dx >= q.w) + (dy < 0 || dy >= q.h) + (dz < 0 || dz >= q.d); if (edges != 1) continue; const a = q.i + dx, b2 = q.j + dy, c2 = q.k + dz; if (a < 0 || b2 < 0 || c2 < 0 || a >= nx || b2 >= ny || c2 >= nz || !solid[id(a, b2, c2)]) return true; } return false; });
  // textura: 1 pixel por cor (paleta 16x16) e máscara de brilho
  const TW = 16, tex = Buffer.alloc(TW * TW * 4), glow = Buffer.alloc(TW * TW * 4);
  pal.forEach((c, i) => { const o = i * 4; tex[o] = c[0]; tex[o + 1] = c[1]; tex[o + 2] = c[2]; tex[o + 3] = 255; if (i >= 8) { glow[o] = c[0]; glow[o + 1] = c[1]; glow[o + 2] = c[2]; glow[o + 3] = 255; } });
  const uvOf = c => { const u = c % TW, v = Math.floor(c / TW); const f = { uv: [u, v], uv_size: [1, 1] }; return { north: f, east: f, south: f, west: f, up: f, down: f }; };
  const r3 = v => Math.round(v * 1000) / 1000;
  const bones = OSSOS[E.id].ossos.map(([name, parent, pivot]) => { const o = { name, pivot }; if (parent) o.parent = parent; o.cubes = []; return o; });
  for (const q of vis) bones[q.b].cubes.push({ origin: [r3(mn[0] + q.i * CELL), r3(mn[1] + q.j * CELL), r3(mn[2] + q.k * CELL)], size: [r3(q.w * CELL), r3(q.h * CELL), r3(q.d * CELL)], uv: uvOf(q.c) });
  for (const b of bones) if (!b.cubes.length) delete b.cubes;
  const geo = { format_version: '1.12.0', 'minecraft:geometry': [{ description: { identifier: 'geometry.entidade_' + E.id, texture_width: TW, texture_height: TW, visible_bounds_width: Math.ceil((mxx[0] - mn[0]) / 16) + 4, visible_bounds_height: Math.ceil((mxx[1] - mn[1]) / 16) + 4, visible_bounds_offset: [0, (mxx[1] - mn[1]) / 32, 0] }, bones }] };
  fs.writeFileSync(path.join(OUT, `entidade_${E.id}.geo.json`), JSON.stringify(geo));
  fs.writeFileSync(path.join(OUT, `entidade_${E.id}.animation.json`), JSON.stringify(animacoes(E.id), null, 1));
  fs.writeFileSync(path.join(OUT, `entidade_${E.id}.png`), png(TW, TW, tex));
  fs.writeFileSync(path.join(OUT, `entidade_${E.id}_glowmask.png`), png(TW, TW, glow));
  // versão compacta para a página de prévia
  const prev = { pal: pal.map(c => '#' + c.map(v => v.toString(16).padStart(2, '0')).join('')), cell: CELL, ossos: OSSOS[E.id].ossos, cubos: vis.map(q => [q.b, r3(mn[0] + q.i * CELL), r3(mn[1] + q.j * CELL), r3(mn[2] + q.k * CELL), q.w, q.h, q.d, q.c]), anim: animacoes(E.id).animations };
  return { prev, n: vis.length, total: cubos.length, vox: solid.reduce((a, b) => a + b, 0) };
}
const tudo = {};
for (const E of ENT) { const t = Date.now(); const r = gerar(E); tudo[E.id] = r.prev; console.log(E.id, 'cubos', r.n, '(de', r.total + ')', 'voxels', r.vox, ((Date.now() - t) / 1000).toFixed(1) + 's'); }
fs.writeFileSync(path.join(OUT, 'previa.json'), JSON.stringify(tudo));
