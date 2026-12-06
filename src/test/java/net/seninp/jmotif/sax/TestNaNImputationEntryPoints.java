package net.seninp.jmotif.sax;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import org.junit.Test;
import net.seninp.jmotif.sax.alphabet.NormalAlphabet;
import net.seninp.jmotif.sax.datastructure.SAXRecords;
import net.seninp.jmotif.sax.discord.BruteForceDiscordImplementation;
import net.seninp.jmotif.sax.discord.DiscordRecord;
import net.seninp.jmotif.sax.discord.DiscordRecords;
import net.seninp.jmotif.sax.discord.HOTSAXImplementation;
import net.seninp.jmotif.sax.motif.BruteForceMotifImplementation;
import net.seninp.jmotif.sax.motif.EMMAImplementation;
import net.seninp.jmotif.sax.motif.MotifRecord;
import net.seninp.jmotif.sax.parallel.ParallelSAXImplementation;
import net.seninp.jmotif.sax.registry.LargeWindowAlgorithm;

/**
 * Every public method that takes a raw series replaces its NaN values by linear interpolation
 * before any other work (the maintainer's ruling of 2026-12-05): its result on a series with NaN
 * equals its result on the same series with the NaN filled in. Before, a window holding a NaN
 * z-normalized to zeros, and a whole-series z-normalization made every value 0.
 *
 * <p>The filled-in values are written out here, not computed with TSProcessor.interpolateNaN:
 * the neighbours are chosen so that the straight line has exact values.
 */
public class TestNaNImputationEntryPoints {

  private static final int W = 50;

  private static final double T = 0.01;

  private static final NumerosityReductionStrategy NONE = NumerosityReductionStrategy.NONE;

  private static final double NAN = Double.NaN;

  /** A result of one call, as a string that is equal for equal results. */
  private interface Call {
    String run(double[] series) throws Exception;
  }

  /** A 400-point random walk with integer-valued anchors around the NaN runs. */
  private static double[] filled() {
    Random r = new Random(11);
    double[] s = new double[400];
    double acc = 0D;
    for (int i = 0; i < s.length; i++) {
      acc += r.nextGaussian();
      s[i] = acc;
    }
    // leading run 0..2 takes s[3]
    s[0] = 4;
    s[1] = 4;
    s[2] = 4;
    s[3] = 4;
    // interior run 121..122 between 2 at 120 and 5 at 123: 3 and 4
    s[120] = 2;
    s[121] = 3;
    s[122] = 4;
    s[123] = 5;
    // interior run 251..253 between -6 at 250 and 2 at 254: -4, -2, 0
    s[250] = -6;
    s[251] = -4;
    s[252] = -2;
    s[253] = 0;
    s[254] = 2;
    // trailing run 397..399 takes s[396]
    s[396] = -1;
    s[397] = -1;
    s[398] = -1;
    s[399] = -1;
    return s;
  }

  private static double[] withNaN() {
    double[] s = filled();
    for (int i : new int[] { 0, 1, 2, 121, 122, 251, 252, 253, 397, 398, 399 }) {
      s[i] = NAN;
    }
    return s;
  }

  private static String records(SAXRecords r) {
    TreeMap<Integer, String> m = new TreeMap<Integer, String>();
    for (Integer i : r.getIndexes()) {
      m.put(i, String.valueOf(r.getByIndex(i).getPayload()));
    }
    return m.toString();
  }

  private static String discords(DiscordRecords d) {
    StringBuilder sb = new StringBuilder();
    for (DiscordRecord r : d) {
      sb.append(r.getPosition()).append('@').append(r.getNNDistance()).append(' ');
    }
    return sb.toString();
  }

  private static String motif(MotifRecord m) {
    return m.getLocation() + " " + m.getOccurrences();
  }

  private static Map<String, Call> entryPoints() throws SAXException {
    final double[] cuts = new NormalAlphabet().getCuts(4);
    final SAXProcessor sp = new SAXProcessor();
    final ArrayList<Integer> skips = new ArrayList<Integer>(Arrays.asList(10, 11, 200));
    Map<String, Call> m = new LinkedHashMap<String, Call>();
    m.put("SAXProcessor.ts2string", s -> String.valueOf(sp.ts2string(s, 8, cuts, T)));
    m.put("SAXProcessor.ts2saxByChunking", s -> records(sp.ts2saxByChunking(s, 8, cuts, T)));
    m.put("SAXProcessor.ts2saxViaWindow",
        s -> records(sp.ts2saxViaWindow(s, W, 4, cuts, NONE, T)));
    m.put("SAXProcessor.ts2saxViaWindowGlobalZNorm",
        s -> records(sp.ts2saxViaWindowGlobalZNorm(s, W, 4, cuts, NONE, T)));
    m.put("SAXProcessor.ts2saxViaWindowSkipping", s -> records(
        sp.ts2saxViaWindowSkipping(s, W, 4, cuts, NONE, T, new ArrayList<Integer>(skips))));
    m.put("SAXProcessor.approximationDistancePAA",
        s -> String.valueOf(sp.approximationDistancePAA(s, W, 4, T)));
    m.put("SAXProcessor.approximationDistanceAlphabet",
        s -> String.valueOf(sp.approximationDistanceAlphabet(s, W, 4, 4, T)));
    m.put("SAXProcessor.ts2Shingles",
        s -> new TreeMap<String, Integer>(sp.ts2Shingles(s, W, 4, 4, NONE, T, 2)).toString());
    m.put("HOTSAXImplementation.series2Discords(Random)", s -> discords(
        HOTSAXImplementation.series2Discords(s, 3, W, 4, 4, NONE, T, new Random(1))));
    m.put("HOTSAXImplementation.series2Discords",
        s -> discords(HOTSAXImplementation.series2Discords(s, 3, W, 4, 4, NONE, T)));
    m.put("BruteForceDiscordImplementation.series2BruteForceDiscords",
        s -> discords(BruteForceDiscordImplementation.series2BruteForceDiscords(s, W, 3,
            new LargeWindowAlgorithm(), T)));
    m.put("BruteForceMotifImplementation.series2BruteForceMotifs",
        s -> motif(BruteForceMotifImplementation.series2BruteForceMotifs(s, W, 3.0, T)));
    m.put("EMMAImplementation.series2EMMAMotifs",
        s -> motif(EMMAImplementation.series2EMMAMotifs(s, W, 3.0, 4, 4, T)));
    m.put("ParallelSAXImplementation.process", s -> {
      ParallelSAXImplementation ps = new ParallelSAXImplementation();
      try {
        return records(ps.process(s, 3, W, 4, 4, NumerosityReductionStrategy.EXACT, T));
      }
      finally {
        ps.shutdown();
      }
    });
    return m;
  }

  @Test
  public void testNaNSeriesGivesTheFilledSeriesResult() throws Exception {
    double[] nan = withNaN();
    double[] before = nan.clone();
    StringBuilder wrong = new StringBuilder();
    for (Map.Entry<String, Call> e : entryPoints().entrySet()) {
      String expected = e.getValue().run(filled());
      String actual = e.getValue().run(nan);
      if (!expected.equals(actual)) {
        wrong.append("\n  ").append(e.getKey()).append(":\n    filled ").append(expected)
            .append("\n    NaN    ").append(actual);
      }
      for (int i = 0; i < nan.length; i++) {
        if (Double.doubleToRawLongBits(before[i]) != Double.doubleToRawLongBits(nan[i])) {
          wrong.append("\n  ").append(e.getKey()).append(" modified the input at ").append(i);
          break;
        }
      }
    }
    if (wrong.length() > 0) {
      fail("results on the series with NaN differ from the filled-in series:" + wrong);
    }
  }

  /**
   * +Infinity and -Infinity are rejected at every entry point, before imputation, with the index
   * of the first one (0-based). Before, they were kept: their windows z-normalized to zeros.
   */
  @Test
  public void testInfiniteSeriesIsAnError() throws Exception {
    double[][] bad = new double[4][];
    String[] message = { "series must be finite, got Inf at index 7",
        "series must be finite, got -Inf at index 3", "series must be finite, got Inf at index 7",
        "series must be finite, got -Inf at index 0" };
    bad[0] = filled();
    bad[0][7] = Double.POSITIVE_INFINITY;
    bad[1] = filled();
    bad[1][3] = Double.NEGATIVE_INFINITY;
    bad[1][9] = Double.POSITIVE_INFINITY; // the first one is named
    // with NaN in the series too: the infinity is reported, not imputed around
    bad[2] = withNaN();
    bad[2][7] = Double.POSITIVE_INFINITY;
    bad[3] = filled();
    bad[3][0] = Double.NEGATIVE_INFINITY;
    StringBuilder wrong = new StringBuilder();
    for (Map.Entry<String, Call> e : entryPoints().entrySet()) {
      for (int k = 0; k < bad.length; k++) {
        try {
          e.getValue().run(bad[k]);
          wrong.append("\n  ").append(e.getKey()).append(" accepted series ").append(k);
        }
        catch (IllegalArgumentException ex) {
          assertEquals(e.getKey() + " series " + k, message[k], ex.getMessage());
        }
        catch (Exception ex) { // NOPMD - any other exception is a wrong outcome, reported below
          wrong.append("\n  ").append(e.getKey()).append(" threw ").append(ex);
        }
      }
    }
    if (wrong.length() > 0) {
      fail("an infinite value not rejected with IllegalArgumentException:" + wrong);
    }
  }

  @Test
  public void testAllNaNSeriesIsAnError() throws Exception {
    double[] nan = new double[400];
    Arrays.fill(nan, NAN);
    StringBuilder wrong = new StringBuilder();
    for (Map.Entry<String, Call> e : entryPoints().entrySet()) {
      try {
        e.getValue().run(nan);
        wrong.append("\n  ").append(e.getKey()).append(" accepted a series of NaN only");
      }
      catch (IllegalArgumentException ex) {
        assertEquals(e.getKey(), "unable to impute NaN: all 400 values of the series are NaN",
            ex.getMessage());
      }
      catch (Exception ex) { // NOPMD - any other exception is a wrong outcome, reported below
        wrong.append("\n  ").append(e.getKey()).append(" threw ").append(ex);
      }
    }
    if (wrong.length() > 0) {
      fail("a series of NaN only not rejected with IllegalArgumentException:" + wrong);
    }
  }
}
