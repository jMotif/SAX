package net.seninp.jmotif.sax;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import java.util.ArrayList;
import java.util.Arrays;
import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.List;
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
 * Every public method that takes a z-normalization threshold rejects 0, a negative value, NaN and
 * +Infinity with IllegalArgumentException, and accepts 0.01. Before the check, a threshold of 0 or
 * below let a flat window (SD 0) through to a division by zero, giving NaN; +Infinity was accepted
 * and z-normalized every window to zeros, until the maintainer's ruling of 2026-12-05.
 *
 * <p>znorm checks the threshold too, so an entry point that lost its own check would still throw
 * once a window reached znorm. The rejection tests therefore use inputs on which no window reaches
 * znorm where one exists (a window longer than the series, every position skipped, a worker range
 * shorter than the window), and check that the exception comes from the entry point's own frame.
 */
public class TestNormalizationThreshold {

  private static final int W = 50;

  private static final NumerosityReductionStrategy NONE = NumerosityReductionStrategy.NONE;

  /** A public call that takes a threshold. */
  private interface ThresholdCall {
    void run(double threshold) throws Exception;
  }

  /** A call that must be rejected by the check in method {@code cls.method}. */
  private static final class Rejection {
    final String name;
    final Class<?> cls;
    final String method;
    final ThresholdCall call;

    Rejection(String name, Class<?> cls, String method, ThresholdCall call) {
      this.name = name;
      this.cls = cls;
      this.method = method;
      this.call = call;
    }
  }

  /** A 30-point random walk, shorter than the window W. */
  private static double[] shortSeries() {
    Random r = new Random(7);
    double[] s = new double[30];
    double acc = 0D;
    for (int i = 0; i < s.length; i++) {
      acc += r.nextGaussian();
      s[i] = acc;
    }
    return s;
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

  /**
   * Bad-threshold calls. Where an input exists on which no window reaches znorm, the call uses it,
   * so only the entry point's own check can reject it. The others (znorm itself, ts2string,
   * ts2saxByChunking, ts2saxViaWindowGlobalZNorm, ts2Shingles, both series2Discords and process)
   * always reach znorm or another checked method; testRejectionComesFromEntryPoint covers them.
   */
  private static List<Rejection> rejections() throws SAXException {
    final double[] s = series();
    final double[] sh = shortSeries();
    final double[] cuts = new NormalAlphabet().getCuts(4);
    final TSProcessor tp = new TSProcessor();
    final SAXProcessor sp = new SAXProcessor();
    final ArrayList<Integer> allSkipped = new ArrayList<Integer>();
    for (int i = 0; i <= s.length - W; i++) {
      allSkipped.add(i);
    }
    List<Rejection> r = new ArrayList<Rejection>();
    r.add(new Rejection("znorm", TSProcessor.class, "znorm",
        t -> tp.znorm(Arrays.copyOfRange(s, 100, 150), t)));
    r.add(new Rejection("ts2string", SAXProcessor.class, "ts2string",
        t -> sp.ts2string(Arrays.copyOfRange(s, 100, 150), 4, cuts, t)));
    r.add(new Rejection("ts2saxByChunking", SAXProcessor.class, "ts2saxByChunking",
        t -> sp.ts2saxByChunking(s, 4, cuts, t)));
    // window longer than the series: without its own check this throws SAXException
    r.add(new Rejection("ts2saxViaWindow, window > series", SAXProcessor.class, "ts2saxViaWindow",
        t -> sp.ts2saxViaWindow(sh, W, 4, cuts, NONE, t)));
    r.add(new Rejection("ts2saxViaWindowGlobalZNorm", SAXProcessor.class,
        "ts2saxViaWindowGlobalZNorm", t -> sp.ts2saxViaWindowGlobalZNorm(sh, W, 4, cuts, NONE, t)));
    r.add(new Rejection("ts2saxViaWindowSkipping, all skipped", SAXProcessor.class,
        "ts2saxViaWindowSkipping", t -> sp.ts2saxViaWindowSkipping(s, W, 4, cuts, NONE, t,
            new ArrayList<Integer>(allSkipped))));
    r.add(new Rejection("approximationDistancePAA, window > series", SAXProcessor.class,
        "approximationDistancePAA", t -> sp.approximationDistancePAA(sh, W, 4, t)));
    r.add(new Rejection("approximationDistanceAlphabet, window > series", SAXProcessor.class,
        "approximationDistanceAlphabet", t -> sp.approximationDistanceAlphabet(sh, W, 4, 4, t)));
    r.add(new Rejection("ts2Shingles", SAXProcessor.class, "ts2Shingles",
        t -> sp.ts2Shingles(sh, W, 4, 4, NONE, t, 2)));
    r.add(new Rejection("series2Discords", HOTSAXImplementation.class, "series2Discords",
        t -> HOTSAXImplementation.series2Discords(sh, 2, W, 4, 4, NONE, t)));
    r.add(new Rejection("series2Discords(Random)", HOTSAXImplementation.class, "series2Discords",
        t -> HOTSAXImplementation.series2Discords(sh, 2, W, 4, 4, NONE, t, new Random(1))));
    // window longer than the series: without its own check this fails the window check
    r.add(new Rejection("series2BruteForceDiscords, window > series",
        BruteForceDiscordImplementation.class, "series2BruteForceDiscords",
        t -> BruteForceDiscordImplementation.series2BruteForceDiscords(sh, W, 2,
            new LargeWindowAlgorithm(), t)));
    r.add(new Rejection("series2BruteForceMotifs, window > series",
        BruteForceMotifImplementation.class, "series2BruteForceMotifs",
        t -> BruteForceMotifImplementation.series2BruteForceMotifs(sh, W, 1.5, t)));
    r.add(new Rejection("series2EMMAMotifs, window > series", EMMAImplementation.class,
        "series2EMMAMotifs", t -> EMMAImplementation.series2EMMAMotifs(sh, W, 1.5, 4, 4, t)));
    r.add(new Rejection("process", ParallelSAXImplementation.class, "process", t -> {
      ParallelSAXImplementation ps = new ParallelSAXImplementation();
      try {
        ps.process(s, 2, W, 4, 4, NONE, t);
      }
      finally {
        ps.shutdown();
      }
    }));
    r.add(new Rejection("SAXWorker constructor", SAXWorker.class, "<init>",
        t -> new SAXWorker(0, s, 0, 200, W, 4, 4, NONE, t)));
    // a range shorter than the window: call() never reaches znorm
    r.add(new Rejection("SAXWorker call, range < window", SAXWorker.class, "<init>",
        t -> new SAXWorker(0, s, 0, 20, W, 4, 4, NONE, t).call()));
    return r;
  }

  private static final double[] BAD = { 0D, -0.01, Double.NaN, Double.POSITIVE_INFINITY,
      Double.NEGATIVE_INFINITY };

  @Test
  public void testRejectsZeroNegativeNaNAndInfinity() throws Exception {
    // collect every call that does not reject a bad threshold, not only the first
    StringBuilder wrong = new StringBuilder();
    for (Rejection r : rejections()) {
      for (double t : BAD) {
        try {
          r.call.run(t);
          wrong.append("\n  ").append(r.name).append(" accepted ").append(t);
        }
        catch (IllegalArgumentException ex) {
          assertEquals(r.name + " at " + t,
              "normalization threshold must be finite and > 0, got " + t, ex.getMessage());
        }
        catch (Exception ex) { // NOPMD - any other exception is a wrong outcome, reported below
          wrong.append("\n  ").append(r.name).append(" at ").append(t).append(" threw ")
              .append(ex);
        }
      }
    }
    if (wrong.length() > 0) {
      fail("bad thresholds not rejected with IllegalArgumentException:" + wrong);
    }
  }

  @Test
  public void testRejectionComesFromEntryPoint() throws Exception {
    StringBuilder wrong = new StringBuilder();
    for (Rejection r : rejections()) {
      try {
        r.call.run(0D);
        wrong.append("\n  ").append(r.name).append(" accepted 0.0");
      }
      catch (IllegalArgumentException ex) {
        StackTraceElement check = ex.getStackTrace()[0];
        StackTraceElement caller = ex.getStackTrace()[1];
        if (!TSProcessor.class.getName().equals(check.getClassName())
            || !"checkNormalizationThreshold".equals(check.getMethodName())
            || !r.cls.getName().equals(caller.getClassName())
            || !r.method.equals(caller.getMethodName())) {
          wrong.append("\n  ").append(r.name).append(": thrown by ").append(check)
              .append(" called from ").append(caller);
        }
      }
    }
    if (wrong.length() > 0) {
      fail("rejection not from the entry point's own check:" + wrong);
    }
  }

  @Test
  public void testParallelRejectsBeforeThreadPool() throws Exception {
    final double[] s = series();
    ParallelSAXImplementation ps = new ParallelSAXImplementation();
    try {
      ps.process(s, 2, W, 4, 4, NONE, 0D);
      fail("process accepted threshold 0");
    }
    catch (IllegalArgumentException ex) {
      // the pool is created on the first parallel run; a rejected call must not have made one
      Field pool = ParallelSAXImplementation.class.getDeclaredField("threadPool");
      pool.setAccessible(true);
      assertNull("thread pool created before the threshold was checked", pool.get(ps));
    }
    finally {
      ps.shutdown();
    }
  }

  @Test
  public void testAcceptsSmallPositive() throws Exception {
    for (Map.Entry<String, ThresholdCall> e : entryPoints().entrySet()) {
      e.getValue().run(0.01);
    }
  }

  @Test
  public void testAcceptsTheLargestFiniteValue() throws Exception {
    // the largest finite threshold still z-normalizes every window to zeros (middle letters)
    double[] window = Arrays.copyOfRange(series(), 0, W);
    for (double z : new TSProcessor().znorm(window, Double.MAX_VALUE)) {
      assertEquals(0D, z, 0D);
    }
    double[] cuts = new NormalAlphabet().getCuts(4);
    String word = String.valueOf(new SAXProcessor().ts2string(window, 4, cuts, Double.MAX_VALUE));
    assertTrue(word, word.equals("cccc"));
  }
}
