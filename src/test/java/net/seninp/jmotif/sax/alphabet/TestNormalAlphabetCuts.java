package net.seninp.jmotif.sax.alphabet;

import static org.junit.Assert.assertEquals;
import org.junit.Test;
import net.seninp.jmotif.sax.SAXException;

/**
 * Pins the bits of the SAX breakpoints for alphabet sizes 2 to 20. They are the normal quantiles
 * Phi^-1(k / a), k = 1 .. a - 1, each the double nearest the exact value (the master branches of
 * jmotif-R and saxpy as of 2026-12-06, not yet released, hard-code the same doubles), written as
 * 17-significant-digit literals in NormalAlphabet. The
 * table below comes from scripts/NormalCuts.py --bits (mpmath, 60 digits). scipy's norm.ppf gives
 * other bits for 116 of the 190, by up to 7 ulp. Up to 2.0.3, 168 of the 190 had other bits: sizes
 * 3 and 4 held 7-digit values, up to 5.0e-8 from the quantile, and the other sizes 15 digits.
 */
public class TestNormalAlphabetCuts {

  private static final long[][] BITS = {
      /* 2 */ { 0x0000000000000000L },
      /* 3 */ { 0xbfdb91093bfdfa2aL, 0x3fdb91093bfdfa2aL },
      /* 4 */ { 0xbfe5956b87528a49L, 0x0000000000000000L, 0x3fe5956b87528a49L },
      /* 5 */ { 0xbfeaee8fa73a1333L, 0xbfd036d6c4a04b5aL, 0x3fd036d6c4a04b5aL, 0x3feaee8fa73a1333L
          },
      /* 6 */ { 0xbfeef51e127b42d5L, 0xbfdb91093bfdfa2aL, 0x0000000000000000L, 0x3fdb91093bfdfa2aL,
          0x3feef51e127b42d5L },
      /* 7 */ { 0xbff114c4d463aeecL, 0xbfe21c40b42d29faL, 0xbfc70aa534914bd2L, 0x3fc70aa534914bd2L,
          0x3fe21c40b42d29faL, 0x3ff114c4d463aeecL },
      /* 8 */ { 0xbff267d4c07b0567L, 0xbfe5956b87528a49L, 0xbfd464965bdc7eafL, 0x0000000000000000L,
          0x3fd464965bdc7eafL, 0x3fe5956b87528a49L, 0x3ff267d4c07b0567L },
      /* 9 */ { 0xbff387be2ca7a36cL, 0xbfe878806bfb1d95L, 0xbfdb91093bfdfa2aL, 0xbfc1e206ee4e5574L,
          0x3fc1e206ee4e5574L, 0x3fdb91093bfdfa2aL, 0x3fe878806bfb1d95L, 0x3ff387be2ca7a36cL },
      /* 10 */ { 0xbff4813c36e26d32L, 0xbfeaee8fa73a1333L, 0xbfe0c7e39582c5fbL, 0xbfd036d6c4a04b5aL,
          0x0000000000000000L, 0x3fd036d6c4a04b5aL, 0x3fe0c7e39582c5fbL, 0x3feaee8fa73a1333L,
          0x3ff4813c36e26d32L },
      /* 11 */ { 0xbff55ce3546fa682L, 0xbfed12163c652e95L, 0xbfe358c35e66e812L, 0xbfd6520368a28633L,
          0xbfbd3b3f58cb6f71L, 0x3fbd3b3f58cb6f71L, 0x3fd6520368a28633L, 0x3fe358c35e66e812L,
          0x3fed12163c652e95L, 0x3ff55ce3546fa682L },
      /* 12 */ { 0xbff620be73275123L, 0xbfeef51e127b42d5L, 0xbfe5956b87528a49L, 0xbfdb91093bfdfa2aL,
          0xbfcaef514fb8e9adL, 0x0000000000000000L, 0x3fcaef514fb8e9adL, 0x3fdb91093bfdfa2aL,
          0x3fe5956b87528a49L, 0x3feef51e127b42d5L, 0x3ff620be73275123L },
      /* 13 */ { 0xbff6d135fb7fe6cdL, 0xbff0523b74b3e5ddL, 0xbfe78fe66614f36cL, 0xbfe013add3da70a1L,
          0xbfd2c6c2134e201dL, 0xbfb8b810bed0e85eL, 0x3fb8b810bed0e85eL, 0x3fd2c6c2134e201dL,
          0x3fe013add3da70a1L, 0x3fe78fe66614f36cL, 0x3ff0523b74b3e5ddL, 0x3ff6d135fb7fe6cdL },
      /* 14 */ { 0xbff77198fd4940faL, 0xbff114c4d463aeecL, 0xbfe9551a7d5047d0L, 0xbfe21c40b42d29faL,
          0xbfd76e495b543bddL, 0xbfc70aa534914bd2L, 0x0000000000000000L, 0x3fc70aa534914bd2L,
          0x3fd76e495b543bddL, 0x3fe21c40b42d29faL, 0x3fe9551a7d5047d0L, 0x3ff114c4d463aeecL,
          0x3ff77198fd4940faL },
      /* 15 */ { 0xbff80472b26be8aeL, 0xbff1c5b8756c7b0fL, 0xbfeaee8fa73a1333L, 0xbfe3ef01ed20c880L,
          0xbfdb91093bfdfa2aL, 0xbfd036d6c4a04b5aL, 0xbfb56a3335628327L, 0x3fb56a3335628327L,
          0x3fd036d6c4a04b5aL, 0x3fdb91093bfdfa2aL, 0x3fe3ef01ed20c880L, 0x3feaee8fa73a1333L,
          0x3ff1c5b8756c7b0fL, 0x3ff80472b26be8aeL },
      /* 16 */ { 0xbff88bc1fbe1dabeL, 0xbff267d4c07b0567L, 0xbfec63812e37d718L, 0xbfe5956b87528a49L,
          0xbfdf481cdb32cce8L, 0xbfd464965bdc7eafL, 0xbfc422c1aadb2493L, 0x0000000000000000L,
          0x3fc422c1aadb2493L, 0x3fd464965bdc7eafL, 0x3fdf481cdb32cce8L, 0x3fe5956b87528a49L,
          0x3fec63812e37d718L, 0x3ff267d4c07b0567L, 0x3ff88bc1fbe1dabeL },
      /* 17 */ { 0xbff9091e9fdaf354L, 0xbff2fd42f4d8d126L, 0xbfedb98b6d3cac78L, 0xbfe716b5e6a142acL,
          0xbfe1531bc91b06b3L, 0xbfd827308a211ed9L, 0xbfcc8b85465204d2L, 0xbfb2e3fc23bc9931L,
          0x3fb2e3fc23bc9931L, 0x3fcc8b85465204d2L, 0x3fd827308a211ed9L, 0x3fe1531bc91b06b3L,
          0x3fe716b5e6a142acL, 0x3fedb98b6d3cac78L, 0x3ff2fd42f4d8d126L, 0x3ff9091e9fdaf354L },
      /* 18 */ { 0xbff97dd303ec7e10L, 0xbff387be2ca7a36cL, 0xbfeef51e127b42d5L, 0xbfe878806bfb1d95L,
          0xbfe2dcd267c679f0L, 0xbfdb91093bfdfa2aL, 0xbfd20fd4508257a3L, 0xbfc1e206ee4e5574L,
          0x0000000000000000L, 0x3fc1e206ee4e5574L, 0x3fd20fd4508257a3L, 0x3fdb91093bfdfa2aL,
          0x3fe2dcd267c679f0L, 0x3fe878806bfb1d95L, 0x3feef51e127b42d5L, 0x3ff387be2ca7a36cL,
          0x3ff97dd303ec7e10L },
      /* 19 */ { 0xbff9eaee65712815L, 0xbff408ae7a638ea6L, 0xbff00ce4e2228d1aL, 0xbfe9bf40e8841434L,
          0xbfe446c7651928ccL, 0xbfdeb0387ad36d44L, 0xbfd581a61dc6c2c4L, 0xbfc97f6dd3a5175eL,
          0xbfb0e6266f4dcdf2L, 0x3fb0e6266f4dcdf2L, 0x3fc97f6dd3a5175eL, 0x3fd581a61dc6c2c4L,
          0x3fdeb0387ad36d44L, 0x3fe446c7651928ccL, 0x3fe9bf40e8841434L, 0x3ff00ce4e2228d1aL,
          0x3ff408ae7a638ea6L, 0x3ff9eaee65712815L },
      /* 20 */ { 0xbffa515209676abdL, 0xbff4813c36e26d32L, 0xbff0953b2d85bb6bL, 0xbfeaee8fa73a1333L,
          0xbfe5956b87528a49L, 0xbfe0c7e39582c5fbL, 0xbfd8a9172c6ccc4dL, 0xbfd036d6c4a04b5aL,
          0xbfc015abc78e92d1L, 0x0000000000000000L, 0x3fc015abc78e92d1L, 0x3fd036d6c4a04b5aL,
          0x3fd8a9172c6ccc4dL, 0x3fe0c7e39582c5fbL, 0x3fe5956b87528a49L, 0x3feaee8fa73a1333L,
          0x3ff0953b2d85bb6bL, 0x3ff4813c36e26d32L, 0x3ffa515209676abdL },
  };

  /** Every cut of every size has the bits of the correctly rounded quantile. */
  @Test
  public void testCutsAreCorrectlyRoundedQuantiles() throws SAXException {
    NormalAlphabet na = new NormalAlphabet();
    for (int size = 2; size <= 20; size++) {
      double[] cuts = na.getCuts(size);
      long[] expected = BITS[size - 2];
      assertEquals("cut count for size " + size, expected.length, cuts.length);
      for (int i = 0; i < cuts.length; i++) {
        assertEquals("size " + size + " cut " + i + ": " + cuts[i], expected[i],
            Double.doubleToLongBits(cuts[i]));
      }
    }
  }
}
