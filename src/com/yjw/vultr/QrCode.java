package com.yjw.vultr;

import java.nio.charset.StandardCharsets;

// Minimal ISO/IEC 18004 QR Code encoder (Byte mode, ECC Level M, Versions 1..15) with zero external dependencies.
public final class QrCode {
 // Data codeword capacity for ECC Level M, versions 1..15 (index = version).
 private static final int[] DATA_CODEWORDS = {
  0, 16, 28, 44, 64, 86, 108, 124, 154, 182, 216, 254, 290, 334, 365, 415
 };
 // ECC codewords per block for Level M, versions 1..15.
 private static final int[] ECC_PER_BLOCK = {
  0, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26, 30, 22, 22, 24, 24
 };
 // Number of error correction blocks for Level M, versions 1..15.
 private static final int[] NUM_BLOCKS = {
  0, 1, 1, 1, 2, 2, 4, 4, 4, 5, 5, 5, 8, 9, 9, 10
 };

 public static boolean[][] encode(String text) {
  if (text == null || text.isEmpty()) throw new IllegalArgumentException("二维码内容不能为空");
  byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
  int version = chooseVersion(bytes.length);
  byte[] data = buildDataCodewords(bytes, version);
  byte[] allCodewords = addEccAndInterleave(data, version);

  int size = version * 4 + 17;
  boolean[][] modules = new boolean[size][size];
  boolean[][] isFunction = new boolean[size][size];

  drawFunctionPatterns(modules, isFunction, version, size);
  drawCodewords(modules, isFunction, allCodewords, size);

  int bestMask = 0;
  int bestPenalty = Integer.MAX_VALUE;
  for (int mask = 0; mask < 8; mask++) {
   applyMask(modules, isFunction, mask, size);
   drawFormatBits(modules, isFunction, mask, size);
   int penalty = penaltyScore(modules, size);
   if (penalty < bestPenalty) {
    bestPenalty = penalty;
    bestMask = mask;
   }
   applyMask(modules, isFunction, mask, size); // undo
  }
  applyMask(modules, isFunction, bestMask, size);
  drawFormatBits(modules, isFunction, bestMask, size);
  return modules;
 }

 private static int chooseVersion(int byteLen) {
  for (int v = 1; v < DATA_CODEWORDS.length; v++) {
   int countBits = v <= 9 ? 8 : 16;
   int neededBits = 4 + countBits + byteLen * 8;
   if (neededBits <= DATA_CODEWORDS[v] * 8) return v;
  }
  throw new IllegalArgumentException("内容过长，无法生成二维码（最多 412 字节）");
 }

 private static byte[] buildDataCodewords(byte[] bytes, int version) {
  int cap = DATA_CODEWORDS[version];
  int[] bits = new int[cap * 8];
  int len = 0;
  len = appendBits(bits, len, 0b0100, 4); // Byte mode
  len = appendBits(bits, len, bytes.length, version <= 9 ? 8 : 16);
  for (byte b : bytes) len = appendBits(bits, len, b & 0xFF, 8);
  int term = Math.min(4, cap * 8 - len);
  len = appendBits(bits, len, 0, term);
  while (len % 8 != 0) bits[len++] = 0;

  byte[] out = new byte[cap];
  int idx = 0;
  for (int i = 0; i < len; i += 8) {
   int v = 0;
   for (int j = 0; j < 8; j++) v = (v << 1) | bits[i + j];
   out[idx++] = (byte) v;
  }
  int pad = 0xEC;
  while (idx < cap) {
   out[idx++] = (byte) pad;
   pad = (pad == 0xEC) ? 0x11 : 0xEC;
  }
  return out;
 }

 private static int appendBits(int[] bits, int pos, int val, int count) {
  for (int i = count - 1; i >= 0; i--) bits[pos++] = (val >>> i) & 1;
  return pos;
 }

 private static byte[] addEccAndInterleave(byte[] data, int version) {
  int numBlocks = NUM_BLOCKS[version];
  int eccLen = ECC_PER_BLOCK[version];
  int rawCodewords = totalDataAndEccCodewords(version);
  int numShortBlocks = numBlocks - (rawCodewords % numBlocks);
  int shortBlockLen = rawCodewords / numBlocks;
  int shortDataLen = shortBlockLen - eccLen;

  byte[][] dataBlocks = new byte[numBlocks][];
  byte[][] eccBlocks = new byte[numBlocks][];
  int[] gen = rsGenerator(eccLen);

  int offset = 0;
  for (int i = 0; i < numBlocks; i++) {
   int dLen = shortDataLen + (i < numShortBlocks ? 0 : 1);
   byte[] block = new byte[dLen];
   System.arraycopy(data, offset, block, 0, dLen);
   offset += dLen;
   dataBlocks[i] = block;
   eccBlocks[i] = rsRemainder(block, gen);
  }

  byte[] result = new byte[rawCodewords];
  int k = 0;
  for (int i = 0; i < shortDataLen + 1; i++) {
   for (int b = 0; b < numBlocks; b++) {
    if (i < dataBlocks[b].length) result[k++] = dataBlocks[b][i];
   }
  }
  for (int i = 0; i < eccLen; i++) {
   for (int b = 0; b < numBlocks; b++) {
    result[k++] = eccBlocks[b][i];
   }
  }
  return result;
 }

 private static int totalDataAndEccCodewords(int version) {
  int size = version * 4 + 17;
  int total = size * size;
  // Subtract finder + separators (3 * 64), timing (2 * (size - 16)), format (31)
  total -= 192 + 2 * (size - 16) + 31;
  int[] align = alignmentPositions(version);
  if (align.length > 0) {
   int n = align.length;
   // (n*n - 3) alignment patterns of 25 modules, minus overlap with timing lines: 2 * (n - 2) * 5
   total -= (n * n - 3) * 25 - 2 * (n - 2) * 5;
  }
  if (version >= 7) total -= 36; // two 3x6 version blocks
  return total / 8;
 }

 private static int[] rsGenerator(int degree) {
  int[] poly = new int[degree];
  poly[degree - 1] = 1;
  int root = 1;
  for (int i = 0; i < degree; i++) {
   for (int j = 0; j < degree; j++) {
    poly[j] = gfMul(poly[j], root);
    if (j + 1 < degree) poly[j] ^= poly[j + 1];
   }
   root = gfMul(root, 2);
  }
  return poly;
 }

 private static byte[] rsRemainder(byte[] data, int[] gen) {
  int[] rem = new int[gen.length];
  for (byte b : data) {
   int factor = (b & 0xFF) ^ rem[0];
   System.arraycopy(rem, 1, rem, 0, rem.length - 1);
   rem[rem.length - 1] = 0;
   for (int i = 0; i < gen.length; i++) rem[i] ^= gfMul(gen[i], factor);
  }
  byte[] out = new byte[rem.length];
  for (int i = 0; i < rem.length; i++) out[i] = (byte) rem[i];
  return out;
 }

 private static int gfMul(int x, int y) {
  int z = 0;
  for (int i = 7; i >= 0; i--) {
   z = (z << 1) ^ ((z >>> 7) * 0x11D);
   z ^= ((y >>> i) & 1) * x;
  }
  return z;
 }

 private static void setFunction(boolean[][] m, boolean[][] f, int x, int y, boolean dark) {
  m[y][x] = dark;
  f[y][x] = true;
 }

 private static void drawFunctionPatterns(boolean[][] m, boolean[][] f, int version, int size) {
  for (int i = 0; i < size; i++) {
   setFunction(m, f, 6, i, i % 2 == 0);
   setFunction(m, f, i, 6, i % 2 == 0);
  }
  drawFinder(m, f, 3, 3, size);
  drawFinder(m, f, size - 4, 3, size);
  drawFinder(m, f, 3, size - 4, size);

  int[] align = alignmentPositions(version);
  for (int i = 0; i < align.length; i++) {
   for (int j = 0; j < align.length; j++) {
    if ((i == 0 && j == 0) || (i == 0 && j == align.length - 1) || (i == align.length - 1 && j == 0)) continue;
    drawAlignment(m, f, align[i], align[j]);
   }
  }
  // Reserve format areas and dark module
  drawFormatBits(m, f, 0, size);
  if (version >= 7) drawVersionBits(m, f, version, size);
 }

 private static void drawFinder(boolean[][] m, boolean[][] f, int cx, int cy, int size) {
  for (int dy = -4; dy <= 4; dy++) {
   for (int dx = -4; dx <= 4; dx++) {
    int x = cx + dx, y = cy + dy;
    if (x < 0 || x >= size || y < 0 || y >= size) continue;
    int d = Math.max(Math.abs(dx), Math.abs(dy));
    setFunction(m, f, x, y, d != 2 && d != 4);
   }
  }
 }

 private static void drawAlignment(boolean[][] m, boolean[][] f, int cx, int cy) {
  for (int dy = -2; dy <= 2; dy++) {
   for (int dx = -2; dx <= 2; dx++) {
    int d = Math.max(Math.abs(dx), Math.abs(dy));
    setFunction(m, f, cx + dx, cy + dy, d != 1);
   }
  }
 }

 private static int[] alignmentPositions(int version) {
  if (version == 1) return new int[0];
  int count = version / 7 + 2;
  int step = (version == 32) ? 26 : ((version * 4 + count * 2 + 1) / (count * 2 - 2)) * 2;
  int[] pos = new int[count];
  pos[0] = 6;
  for (int i = count - 1, p = version * 4 + 10; i >= 1; i--, p -= step) pos[i] = p;
  return pos;
 }

 private static void drawFormatBits(boolean[][] m, boolean[][] f, int mask, int size) {
  // ECC Level M format indicator is 0b00
  int data = (0b00 << 3) | mask;
  int rem = data;
  for (int i = 0; i < 10; i++) rem = (rem << 1) ^ ((rem >>> 9) * 0x537);
  int bits = ((data << 10) | rem) ^ 0x5412;

  for (int i = 0; i <= 5; i++) setFunction(m, f, 8, i, ((bits >>> i) & 1) != 0);
  setFunction(m, f, 8, 7, ((bits >>> 6) & 1) != 0);
  setFunction(m, f, 8, 8, ((bits >>> 7) & 1) != 0);
  setFunction(m, f, 7, 8, ((bits >>> 8) & 1) != 0);
  for (int i = 9; i < 15; i++) setFunction(m, f, 14 - i, 8, ((bits >>> i) & 1) != 0);

  for (int i = 0; i < 8; i++) setFunction(m, f, size - 1 - i, 8, ((bits >>> i) & 1) != 0);
  for (int i = 8; i < 15; i++) setFunction(m, f, 8, size - 15 + i, ((bits >>> i) & 1) != 0);
  setFunction(m, f, 8, size - 8, true); // Dark module
 }

 private static void drawVersionBits(boolean[][] m, boolean[][] f, int version, int size) {
  int rem = version;
  for (int i = 0; i < 12; i++) rem = (rem << 1) ^ ((rem >>> 11) * 0x1F25);
  int bits = (version << 12) | rem;
  for (int i = 0; i < 18; i++) {
   boolean bit = ((bits >>> i) & 1) != 0;
   int a = size - 11 + i % 3;
   int b = i / 3;
   setFunction(m, f, a, b, bit);
   setFunction(m, f, b, a, bit);
  }
 }

 private static void drawCodewords(boolean[][] m, boolean[][] f, byte[] codewords, int size) {
  int bitIdx = 0;
  for (int right = size - 1; right >= 1; right -= 2) {
   if (right == 6) right = 5;
   for (int vert = 0; vert < size; vert++) {
    int y = (((right + 1) & 2) == 0) ? (size - 1 - vert) : vert;
    for (int j = 0; j < 2; j++) {
     int x = right - j;
     if (!f[y][x]) {
      boolean dark = false;
      if (bitIdx < codewords.length * 8) {
       dark = (((codewords[bitIdx >>> 3] & 0xFF) >>> (7 - (bitIdx & 7))) & 1) != 0;
       bitIdx++;
      }
      m[y][x] = dark;
     }
    }
   }
  }
 }

 private static void applyMask(boolean[][] m, boolean[][] f, int mask, int size) {
  for (int y = 0; y < size; y++) {
   for (int x = 0; x < size; x++) {
    if (f[y][x]) continue;
    boolean invert;
    switch (mask) {
     case 0: invert = (x + y) % 2 == 0; break;
     case 1: invert = y % 2 == 0; break;
     case 2: invert = x % 3 == 0; break;
     case 3: invert = (x + y) % 3 == 0; break;
     case 4: invert = (x / 3 + y / 2) % 2 == 0; break;
     case 5: invert = (x * y) % 2 + (x * y) % 3 == 0; break;
     case 6: invert = ((x * y) % 2 + (x * y) % 3) % 2 == 0; break;
     default: invert = ((x + y) % 2 + (x * y) % 3) % 2 == 0; break;
    }
    if (invert) m[y][x] = !m[y][x];
   }
  }
 }

 private static int penaltyScore(boolean[][] m, int size) {
  int penalty = 0;
  // Rule 1: adjacent modules in row/col in same color
  for (int y = 0; y < size; y++) {
   int run = 1;
   for (int x = 1; x < size; x++) {
    if (m[y][x] == m[y][x - 1]) run++;
    else { if (run >= 5) penalty += run - 2; run = 1; }
   }
   if (run >= 5) penalty += run - 2;
  }
  for (int x = 0; x < size; x++) {
   int run = 1;
   for (int y = 1; y < size; y++) {
    if (m[y][x] == m[y - 1][x]) run++;
    else { if (run >= 5) penalty += run - 2; run = 1; }
   }
   if (run >= 5) penalty += run - 2;
  }
  // Rule 2: 2x2 blocks of same color
  for (int y = 0; y < size - 1; y++) {
   for (int x = 0; x < size - 1; x++) {
    boolean c = m[y][x];
    if (c == m[y][x + 1] && c == m[y + 1][x] && c == m[y + 1][x + 1]) penalty += 3;
   }
  }
  // Rule 4: balance of dark modules
  int dark = 0;
  for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) if (m[y][x]) dark++;
  int k = Math.abs(dark * 20 - size * size * 10) / (size * size);
  penalty += k * 10;
  return penalty;
 }
}
