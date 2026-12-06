package net.seninp.jmotif.sax.alphabet;

import static org.junit.Assert.assertEquals;
import org.junit.Test;
import net.seninp.jmotif.sax.SAXException;

/**
 * Pins the bits of the central lines (NormalAlphabet.getCentralCuts) for alphabet sizes 2 to 20.
 * For letter k = 1 .. a they are the quantiles Phi^-1((2k - 1) / (2a)), the median of the
 * letter's interval, each the double nearest the exact value. The table below comes from
 * scripts/NormalCuts.py --centers --bits (mpmath, 60 digits). Up to 2.0.3, 186 of the 209 had
 * other bits, by up to 4.9e-15, and the middle line of sizes 5, 11 and 13 was not 0.
 */
public class TestNormalAlphabetCentralCuts {

  private static final long[][] BITS = {
      /* 2 */ { 0xbfe5956b87528a49L, 0x3fe5956b87528a49L },
      /* 3 */ { 0xbfeef51e127b42d5L, 0x0000000000000000L, 0x3feef51e127b42d5L },
      /* 4 */ { 0xbff267d4c07b0567L, 0xbfd464965bdc7eafL, 0x3fd464965bdc7eafL, 0x3ff267d4c07b0567L
          },
      /* 5 */ { 0xbff4813c36e26d32L, 0xbfe0c7e39582c5fbL, 0x0000000000000000L, 0x3fe0c7e39582c5fbL,
          0x3ff4813c36e26d32L },
      /* 6 */ { 0xbff620be73275123L, 0xbfe5956b87528a49L, 0xbfcaef514fb8e9adL, 0x3fcaef514fb8e9adL,
          0x3fe5956b87528a49L, 0x3ff620be73275123L },
      /* 7 */ { 0xbff77198fd4940faL, 0xbfe9551a7d5047d0L, 0xbfd76e495b543bddL, 0x0000000000000000L,
          0x3fd76e495b543bddL, 0x3fe9551a7d5047d0L, 0x3ff77198fd4940faL },
      /* 8 */ { 0xbff88bc1fbe1dabeL, 0xbfec63812e37d718L, 0xbfdf481cdb32cce8L, 0xbfc422c1aadb2493L,
          0x3fc422c1aadb2493L, 0x3fdf481cdb32cce8L, 0x3fec63812e37d718L, 0x3ff88bc1fbe1dabeL },
      /* 9 */ { 0xbff97dd303ec7e10L, 0xbfeef51e127b42d5L, 0xbfe2dcd267c679f0L, 0xbfd20fd4508257a3L,
          0x0000000000000000L, 0x3fd20fd4508257a3L, 0x3fe2dcd267c679f0L, 0x3feef51e127b42d5L,
          0x3ff97dd303ec7e10L },
      /* 10 */ { 0xbffa515209676abdL, 0xbff0953b2d85bb6bL, 0xbfe5956b87528a49L, 0xbfd8a9172c6ccc4dL,
          0xbfc015abc78e92d1L, 0x3fc015abc78e92d1L, 0x3fd8a9172c6ccc4dL, 0x3fe5956b87528a49L,
          0x3ff0953b2d85bb6bL, 0x3ffa515209676abdL },
      /* 11 */ { 0xbffb0cc9440fa348L, 0xbff18c81e4553f43L, 0xbfe7ee7525d14f0dL, 0xbfde422d4d243f7eL,
          0xbfcd6cd7bf6fb208L, 0x0000000000000000L, 0x3fcd6cd7bf6fb208L, 0x3fde422d4d243f7eL,
          0x3fe7ee7525d14f0dL, 0x3ff18c81e4553f43L, 0x3ffb0cc9440fa348L },
      /* 12 */ { 0xbffbb4e5b9cfe1d2L, 0xbff267d4c07b0567L, 0xbfe9fdb02fd57a07L, 0xbfe18d7e9a2a1960L,
          0xbfd464965bdc7eafL, 0xbfbac94215ee0f51L, 0x3fbac94215ee0f51L, 0x3fd464965bdc7eafL,
          0x3fe18d7e9a2a1960L, 0x3fe9fdb02fd57a07L, 0x3ff267d4c07b0567L, 0x3ffbb4e5b9cfe1d2L },
      /* 13 */ { 0xbffc4d1b7bcc8a60L, 0xbff32c9031d99347L, 0xbfebd251ce14807bL, 0xbfe3af3c65d547daL,
          0xbfd9539030ee4810L, 0xbfc8d5ea071b7140L, 0x0000000000000000L, 0x3fc8d5ea071b7140L,
          0x3fd9539030ee4810L, 0x3fe3af3c65d547daL, 0x3febd251ce14807bL, 0x3ff32c9031d99347L,
          0x3ffc4d1b7bcc8a60L },
      /* 14 */ { 0xbffcd809239d095aL, 0xbff3deafb68f49bbL, 0xbfed7761bf1d0accL, 0xbfe5956b87528a49L,
          0xbfddad6346da4209L, 0xbfd1667b64e8127fL, 0xbfb6f2cd1634fab8L, 0x3fb6f2cd1634fab8L,
          0x3fd1667b64e8127fL, 0x3fddad6346da4209L, 0x3fe5956b87528a49L, 0x3fed7761bf1d0accL,
          0x3ff3deafb68f49bbL, 0x3ffcd809239d095aL },
      /* 15 */ { 0xbffd57b6df87c2fbL, 0xbff4813c36e26d32L, 0xbfeef51e127b42d5L, 0xbfe74b10d05521f9L,
          0xbfe0c7e39582c5fbL, 0xbfd5cdf1ad108a8dL, 0xbfc57d8cfde13360L, 0x0000000000000000L,
          0x3fc57d8cfde13360L, 0x3fd5cdf1ad108a8dL, 0x3fe0c7e39582c5fbL, 0x3fe74b10d05521f9L,
          0x3feef51e127b42d5L, 0x3ff4813c36e26d32L, 0x3ffd57b6df87c2fbL },
      /* 16 */ { 0xbffdcdbfee3cb022L, 0xbff51692983b0b7dL, 0xbff028eb73a355daL, 0xbfe8d87273010eeeL,
          0xbfe288402c1e614fL, 0xbfd9be770ed7b91fL, 0xbfce5ca3830dff7fL, 0xbfb412d5fc4a071aL,
          0x3fb412d5fc4a071aL, 0x3fce5ca3830dff7fL, 0x3fd9be770ed7b91fL, 0x3fe288402c1e614fL,
          0x3fe8d87273010eeeL, 0x3ff028eb73a355daL, 0x3ff51692983b0b7dL, 0x3ffdcdbfee3cb022L },
      /* 17 */ { 0xbffe3b6ecbd192cdL, 0xbff5a0928726ea08L, 0xbff0c93e0137646cL, 0xbfea43edc5067fefL,
          0xbfe41ffbbce17ebfL, 0xbfdd4d722f86fbbbL, 0xbfd327d82bfaad82L, 0xbfc2f13dda4042e4L,
          0x0000000000000000L, 0x3fc2f13dda4042e4L, 0x3fd327d82bfaad82L, 0x3fdd4d722f86fbbbL,
          0x3fe41ffbbce17ebfL, 0x3fea43edc5067fefL, 0x3ff0c93e0137646cL, 0x3ff5a0928726ea08L,
          0x3ffe3b6ecbd192cdL },
      /* 18 */ { 0xbffea1d0dc29d783L, 0xbff620be73275123L, 0xbff15d7da69b9509L, 0xbfeb9281b7e88176L,
          0xbfe5956b87528a49L, 0xbfe04588c008ff9aL, 0xbfd6c05ae1aa60d5L, 0xbfcaef514fb8e9adL,
          0xbfb1d6def5cac938L, 0x3fb1d6def5cac938L, 0x3fcaef514fb8e9adL, 0x3fd6c05ae1aa60d5L,
          0x3fe04588c008ff9aL, 0x3fe5956b87528a49L, 0x3feb9281b7e88176L, 0x3ff15d7da69b9509L,
          0x3ff620be73275123L, 0x3ffea1d0dc29d783L },
      /* 19 */ { 0xbfff01c478d00326L, 0xbff6985200b382a3L, 0xbff1e740e743fb17L, 0xbfecc82bb729f838L,
          0xbfe6ed8c2a5dc46bL, 0xbfe1c1edc256a7c4L, 0xbfda07c52811c3c4L, 0xbfd1166e8735a83fL,
          0xbfc0efa0a6aeede0L, 0x0000000000000000L, 0x3fc0efa0a6aeede0L, 0x3fd1166e8735a83fL,
          0x3fda07c52811c3c4L, 0x3fe1c1edc256a7c4L, 0x3fe6ed8c2a5dc46bL, 0x3fecc82bb729f838L,
          0x3ff1e740e743fb17L, 0x3ff6985200b382a3L, 0x3fff01c478d00326L },
      /* 20 */ { 0xbfff5c0331eeff85L, 0xbff7085226d3e524L, 0xbff267d4c07b0567L, 0xbfede827cd0b470aL,
          0xbfe82c5c22240196L, 0xbfe320d9d80691adL, 0xbfdd0a7091bc38c4L, 0xbfd464965bdc7eafL,
          0xbfc8350857f4d117L, 0xbfb00d8d2880ee61L, 0x3fb00d8d2880ee61L, 0x3fc8350857f4d117L,
          0x3fd464965bdc7eafL, 0x3fdd0a7091bc38c4L, 0x3fe320d9d80691adL, 0x3fe82c5c22240196L,
          0x3fede827cd0b470aL, 0x3ff267d4c07b0567L, 0x3ff7085226d3e524L, 0x3fff5c0331eeff85L },
  };

  /** Every central line of every size has the bits of the correctly rounded quantile. */
  @Test
  public void testCentralLinesAreCorrectlyRoundedQuantiles() throws SAXException {
    NormalAlphabet na = new NormalAlphabet();
    for (int size = 2; size <= 20; size++) {
      double[] centers = na.getCentralCuts(size);
      long[] expected = BITS[size - 2];
      assertEquals("line count for size " + size, expected.length, centers.length);
      for (int i = 0; i < centers.length; i++) {
        assertEquals("size " + size + " line " + i + ": " + centers[i], expected[i],
            Double.doubleToLongBits(centers[i]));
      }
    }
  }

  /** The lines are symmetric about 0, and for odd sizes the middle line is exactly 0. */
  @Test
  public void testCentralLinesAreSymmetric() throws SAXException {
    NormalAlphabet na = new NormalAlphabet();
    for (int size = 2; size <= 20; size++) {
      double[] centers = na.getCentralCuts(size);
      for (int i = 0; i < size; i++) {
        assertEquals("size " + size + " line " + i, -centers[size - 1 - i], centers[i], 0.0);
      }
      if (size % 2 == 1) {
        assertEquals("size " + size + " middle line", 0L,
            Double.doubleToLongBits(centers[size / 2]));
      }
    }
  }
}
