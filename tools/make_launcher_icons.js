const fs = require("fs");
const path = require("path");
const zlib = require("zlib");

const ROOT = path.join(__dirname, "..", "app", "src", "main", "res");
const DENSITIES = {
  "mipmap-mdpi": 48,
  "mipmap-hdpi": 72,
  "mipmap-xhdpi": 96,
  "mipmap-xxhdpi": 144,
  "mipmap-xxxhdpi": 192,
};

const WHITE = [255, 255, 255];
const GREEN = [11, 110, 79];
const LIP = [8, 63, 46];
const PAGE = [232, 246, 238];
const LINE = [212, 240, 228];
const GOLD = [232, 197, 71];
const SHADOW = [220, 220, 220];

function crc32(buf) {
  return zlib.crc32(buf) >>> 0;
}

function chunk(tag, data) {
  const tagBuf = Buffer.from(tag);
  const len = Buffer.alloc(4);
  len.writeUInt32BE(data.length, 0);
  const crcBuf = Buffer.concat([tagBuf, data]);
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(crcBuf), 0);
  return Buffer.concat([len, tagBuf, data, crc]);
}

function writePng(file, w, h, rgb) {
  const rows = [];
  for (let y = 0; y < h; y++) {
    rows.push(Buffer.from([0]));
    rows.push(rgb.subarray(y * w * 3, (y + 1) * w * 3));
  }
  const raw = Buffer.concat(rows);
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(w, 0);
  ihdr.writeUInt32BE(h, 4);
  ihdr[8] = 8;
  ihdr[9] = 2;
  const png = Buffer.concat([
    Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
    chunk("IHDR", ihdr),
    chunk("IDAT", zlib.deflateSync(raw, { level: 9 })),
    chunk("IEND", Buffer.alloc(0)),
  ]);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, png);
}

function fillRect(buf, size, x0, y0, x1, y1, color) {
  x0 = Math.max(0, Math.floor(x0));
  y0 = Math.max(0, Math.floor(y0));
  x1 = Math.min(size, Math.ceil(x1));
  y1 = Math.min(size, Math.ceil(y1));
  const [r, g, b] = color;
  for (let y = y0; y < y1; y++) {
    const row = y * size * 3;
    for (let x = x0; x < x1; x++) {
      const i = row + x * 3;
      buf[i] = r;
      buf[i + 1] = g;
      buf[i + 2] = b;
    }
  }
}

function fillPoly(buf, size, pts, color) {
  if (pts.length < 3) return;
  const miny = Math.max(0, Math.floor(Math.min(...pts.map((p) => p[1]))));
  const maxy = Math.min(size - 1, Math.floor(Math.max(...pts.map((p) => p[1]))));
  const [r, g, b] = color;
  for (let y = miny; y <= maxy; y++) {
    const xs = [];
    for (let i = 0; i < pts.length; i++) {
      const [x1, y1] = pts[i];
      const [x2, y2] = pts[(i + 1) % pts.length];
      if ((y1 <= y && y < y2) || (y2 <= y && y < y1)) {
        const t = y2 !== y1 ? (y - y1) / (y2 - y1) : 0;
        xs.push(x1 + t * (x2 - x1));
      }
    }
    xs.sort((a, c) => a - c);
    for (let i = 0; i + 1 < xs.length; i += 2) {
      const xa = Math.max(0, Math.floor(xs[i]));
      const xb = Math.min(size, Math.ceil(xs[i + 1]) + 1);
      const row = y * size * 3;
      for (let x = xa; x < xb; x++) {
        const idx = row + x * 3;
        buf[idx] = r;
        buf[idx + 1] = g;
        buf[idx + 2] = b;
      }
    }
  }
}

function inCircle(x, y, size) {
  const cx = (size - 1) / 2;
  const rad = size / 2 - 0.5;
  return (x - cx) ** 2 + (y - cx) ** 2 <= rad * rad;
}

function drawNotebook(size, roundMask) {
  const buf = Buffer.alloc(size * size * 3, 255);
  const left = size * 0.22;
  const top = size * 0.2;
  const w = size * 0.48;
  const h = size * 0.56;
  const spine = size * 0.08;
  const edge = size * 0.08;
  fillRect(buf, size, left + size * 0.04, top + size * 0.05, left + w + edge, top + h + size * 0.05, SHADOW);
  fillPoly(
    buf,
    size,
    [
      [left + w, top],
      [left + w + edge, top + size * 0.06],
      [left + w + edge, top + h + size * 0.04],
      [left + w, top + h],
    ],
    PAGE
  );
  fillRect(buf, size, left, top, left + w, top + h, GREEN);
  fillRect(buf, size, left, top + h - size * 0.05, left + w, top + h, LIP);
  fillRect(buf, size, left, top, left + spine, top + h, LIP);
  fillRect(buf, size, left, top + h * 0.28, left + spine, top + h * 0.28 + size * 0.05, GOLD);
  const lineX = left + spine + size * 0.06;
  const lineW = w * 0.62;
  const lineH = Math.max(2, size * 0.035);
  for (let i = 0; i < 4; i++) {
    const ly = top + h * 0.22 + i * h * 0.16;
    const lw = lineW - i * size * 0.03;
    fillRect(buf, size, lineX, ly, lineX + lw, ly + lineH, LINE);
  }
  const bmX = left + w * 0.62;
  const bmW = size * 0.08;
  fillPoly(
    buf,
    size,
    [
      [bmX, top],
      [bmX + bmW, top],
      [bmX + bmW, top + h * 0.32],
      [bmX + bmW / 2, top + h * 0.24],
      [bmX, top + h * 0.32],
    ],
    GOLD
  );
  if (roundMask) {
    for (let y = 0; y < size; y++) {
      for (let x = 0; x < size; x++) {
        if (!inCircle(x, y, size)) {
          const i = (y * size + x) * 3;
          buf[i] = buf[i + 1] = buf[i + 2] = 255;
        }
      }
    }
  }
  return buf;
}

for (const [folder, size] of Object.entries(DENSITIES)) {
  const dir = path.join(ROOT, folder);
  writePng(path.join(dir, "ic_launcher.png"), size, size, drawNotebook(size, false));
  writePng(path.join(dir, "ic_launcher_round.png"), size, size, drawNotebook(size, true));
  console.log(folder, size);
}
console.log("ok");
