package net.seninp.jmotif.sax;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import org.junit.Test;
import net.seninp.jmotif.sax.alphabet.NormalAlphabet;
import net.seninp.jmotif.sax.discord.BruteForceDiscordImplementation;
import net.seninp.jmotif.sax.discord.HOTSAXImplementation;
import net.seninp.jmotif.sax.motif.BruteForceMotifImplementation;
import net.seninp.jmotif.sax.motif.EMMAImplementation;
import net.seninp.jmotif.sax.parallel.ParallelSAXImplementation;
import net.seninp.jmotif.sax.parallel.SAXWorker;
import net.seninp.jmotif.sax.registry.LargeWindowAlgorithm;

/**
 * Every public method that takes a z-normalization threshold rejects 0, a negative value and NaN
 * with IllegalArgumentException, and accepts 0.01 and +Infinity. Before the check, a threshold of
 * 0 or below let a flat window (SD 0) through to a division by zero, giving NaN.
 */
public class TestNormalizationThreshold {

  private static final int W = 50;

  private static final NumerosityReductionStrategy NONE = NumerosityReductionStrategy.NONE;

  /** A public call that takes a threshold. */
  private interface ThresholdCall {
    void run(double threshold) throws Exception;
  }

  /** A 400-point random walk with a flat stretch at 100..199, so some windows have SD 0. */
  private static double[] series() {
    Random r = new Random(42);
    double[] s = new double[400];
    double acc = 0D;
    for (int i = 0; i < s.length; i++) {
      acc += r.nextGaussian();
      s[i] = (i >= 100 && i < 200) ? 7.7 : acc;
    }
    return s;
  }

  private static Map<String, ThresholdCall> entryPoints() throws SAXException {
    final double[] s = series();
    final double[] cuts = new NormalAlphabet().getCuts(4);
    final TSProcessor tp = new TSProcessor();
    final SAXProcessor sp = new SAXProcessor();
    Map<String, ThresholdCall> m = new LinkedHashMap<String, ThresholdCall>();
    m.put("TSProcessor.znorm", t -> tp.znorm(Arrays.copyOfRange(s, 100, 150), t));
    m.put("SAXProcessor.ts2string", t -> sp.ts2string(Arrays.copyOfRange(s, 100, 150), 4, cuts, t));
    m.put("SAXProcessor.ts2saxByChunking", t -> sp.ts2saxByChunking(s, 4, cuts, t));
    m.put("SAXProcessor.ts2saxViaWindow", t -> sp.ts2saxViaWindow(s, W, 4, cuts, NONE, t));
    m.put("SAXProcessor.ts2saxViaWindowGlobalZNorm",
        t -> sp.ts2saxViaWindowGlobalZNorm(s, W, 4, cuts, NONE, t));
    m.put("SAXProcessor.ts2saxViaWindowSkipping",
        t -> sp.ts2saxViaWindowSkipping(s, W, 4, cuts, NONE, t, new ArrayList<Integer>()));
    m.put("SAXProcessor.approximationDistancePAA", t -> sp.approximationDistancePAA(s, W, 4, t));
    m.put("SAXProcessor.approximationDistanceAlphabet",
        t -> sp.approximationDistanceAlphabet(s, W, 4, 4, t));
    m.put("SAXProcessor.ts2Shingles", t -> sp.ts2Shingles(s, W, 4, 4, NONE, t, 2));
    m.put("HOTSAXImplementation.series2Discords",
        t -> HOTSAXImplementation.series2Discords(s, 2, W, 4, 4, NONE, t));
    m.put("HOTSAXImplementation.series2Discords(Random)",
        t -> HOTSAXImplementation.series2Discords(s, 2, W, 4, 4, NONE, t, new Random(1)));
    m.put("BruteForceDiscordImplementation.series2BruteForceDiscords",
        t -> BruteForceDiscordImplementation.series2BruteForceDiscords(s, W, 2,
            new LargeWindowAlgorithm(), t));
    m.put("BruteForceMotifImplementation.series2BruteForceMotifs",
        t -> BruteForceMotifImplementation.series2BruteForceMotifs(s, W, 1.5, t));
    m.put("EMMAImplementation.series2EMMAMotifs",
        t -> EMMAImplementation.series2EMMAMotifs(s, W, 1.5, 4, 4, t));
    m.put("ParallelSAXImplementation.process", t -> {
      ParallelSAXImplementation ps = new ParallelSAXImplementation();
      try {
        ps.process(s, 2, W, 4, 4, NONE, t);
      }
      finally {
        ps.shutdown();
      }
    });
    m.put("SAXWorker", t -> new SAXWorker(0, s, 0, 200, W, 4, 4, NONE, t).call());
    return m;
  }

  @Test
  public void testRejectsZeroNegativeAndNaN() throws Exception {
    double[] bad = { 0D, -0.01, Double.NaN };
    // collect every entry point that accepts a bad threshold, not only the first
    StringBuilder accepted = new StringBuilder();
    for (Map.Entry<String, ThresholdCall> e : entryPoints().entrySet()) {
      for (double t : bad) {
        try {
          e.getValue().run(t);
          accepted.append("\n  ").append(e.getKey()).append(" accepted ").append(t);
        }
        catch (IllegalArgumentException ex) {
          assertEquals(e.getKey() + " at " + t,
              "normalization threshold must be > 0, got " + t, ex.getMessage());
        }
      }
    }
    if (accepted.length() > 0) {
      fail("bad thresholds accepted:" + accepted);
    }
  }

  @Test
  public void testAcceptsSmallPositiveAndInfinity() throws Exception {
    double[] good = { 0.01, Double.POSITIVE_INFINITY };
    for (Map.Entry<String, ThresholdCall> e : entryPoints().entrySet()) {
      for (double t : good) {
        e.getValue().run(t);
      }
    }
  }

  @Test
  public void testInfinityGivesZerosAndMiddleLetters() throws Exception {
    double[] window = Arrays.copyOfRange(series(), 0, W);
    for (double z : new TSProcessor().znorm(window, Double.POSITIVE_INFINITY)) {
      assertEquals(0D, z, 0D);
    }
    double[] cuts = new NormalAlphabet().getCuts(4);
    String word = String.valueOf(
        new SAXProcessor().ts2string(window, 4, cuts, Double.POSITIVE_INFINITY));
    assertTrue(word, word.equals("cccc"));
  }
}
