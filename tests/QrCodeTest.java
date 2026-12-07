import com.yjw.vultr.QrCode;
public class QrCodeTest {
 public static void main(String[] args) {
  // Short payload (v1: 21x21)
  boolean[][] v1 = QrCode.encode("hello");
  if (v1.length != 21 || v1[0].length != 21) throw new AssertionError("expected v1 21x21, got " + v1.length);
  // Check top-left finder pattern center 3x3 dark and border
  if (!v1[0][0] || !v1[3][3] || v1[1][1] || v1[7][0]) throw new AssertionError("finder pattern broken");
  // Realistic ss:// payload (~115 bytes)
  boolean[][] ss = QrCode.encode("ss://Y2hhY2hhMjAtaWV0Zi1wb2x5MTMwNTowYWU4MmY3YjU2YmMyMjFjMDYxZGUyMTc4NTQ1Y2U2Yw@64.177.116.227:8388#Vultr-Proxy");
  if (ss.length < 41 || ss.length != ss[0].length) throw new AssertionError("unexpected ss QR size: " + ss.length);
  // Realistic shadowrocket://add/sub:// payload (~200 bytes, triggers version >= 7 with version info bits)
  StringBuilder longText = new StringBuilder("shadowrocket://add/sub://");
  for (int i = 0; i < 180; i++) longText.append('A');
  boolean[][] sr = QrCode.encode(longText.toString());
  if (sr.length < 45 || sr.length != sr[0].length) throw new AssertionError("unexpected long QR size: " + sr.length);
  // Max length boundary (400 bytes -> v15)
  StringBuilder maxText = new StringBuilder();
  for (int i = 0; i < 400; i++) maxText.append('x');
  boolean[][] v15 = QrCode.encode(maxText.toString());
  if (v15.length != 77) throw new AssertionError("expected v15 77x77, got " + v15.length);
  // Empty rejected
  try { QrCode.encode(""); throw new AssertionError("empty accepted"); } catch (IllegalArgumentException expected) {}
  System.out.println("PASS: QR code generation across versions 1..15, finder patterns, and input validation");
 }
}
