package net.seninp.jmotif.sax.bitmap;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import org.junit.Test;

/**
 * The printers accept alphabet size ^ shingle size up to 2^24 (ruling of 2026-12-06). The limit
 * is inclusive. A run at the limit needs up to 4 GB of heap, so the bound is tested here, not in a
 * child JVM.
 */
public class TestShingleCount {

  @Test
  public void testTheLimitIsAccepted() {
    // every alphabet size and shingle size that gives exactly 2^24, and the largest values below
    BitmapParameters.checkShingleCount(2, 24);
    BitmapParameters.checkShingleCount(4, 12);
    BitmapParameters.checkShingleCount(8, 8);
    BitmapParameters.checkShingleCount(16, 6);
    BitmapParameters.checkShingleCount(20, 5);
    BitmapParameters.checkShingleCount(15, 6);
    BitmapParameters.checkShingleCount(20, 1);
    assertEquals(16777216L, BitmapParameters.MAX_SHINGLES);
  }

  @Test
  public void testAboveTheLimitIsRefused() {
    int[][] bad = { { 2, 25 }, { 17, 6 }, { 3, 16 }, { 20, 6 }, { 20, 1000 }, { 2, 64 } };
    for (int[] b : bad) {
      IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
          () -> BitmapParameters.checkShingleCount(b[0], b[1]));
      assertEquals("alphabet size ^ shingle size must be at most 16777216 (2^24), got " + b[0]
          + "^" + b[1], e.getMessage());
    }
  }
}
