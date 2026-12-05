package net.seninp.jmotif.sax.discord;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.slf4j.LoggerFactory;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import net.seninp.jmotif.sax.NumerosityReductionStrategy;
import net.seninp.jmotif.sax.registry.LargeWindowAlgorithm;

/**
 * A discord whose nearest-neighbour distance is below 1e-9 is round-off of a repeating pattern
 * and is not reported (the maintainer's ruling of 2026-12-05). The search stops at the first such
 * candidate, returns the discords found so far and logs one INFO line. Before, brute force and
 * HOT-SAX stopped only at a distance of exactly 0, and HOT-SAX logged nothing then.
 */
public class TestDiscordTolerance {

  private static final int W = 50;

  private static final double THRESHOLD = 0.01;

  private static final String STOP = "stopping the discord search";

  private final List<Logger> loggers = new ArrayList<Logger>();

  private final List<Level> levels = new ArrayList<Level>();

  private ListAppender<ILoggingEvent> appender;

  @Before
  public void captureLogs() {
    appender = new ListAppender<ILoggingEvent>();
    appender.start();
    for (Class<?> c : new Class<?>[] { BruteForceDiscordImplementation.class,
        HOTSAXImplementation.class }) {
      Logger l = (Logger) LoggerFactory.getLogger(c);
      loggers.add(l);
      levels.add(l.getLevel());
      l.setLevel(Level.INFO);
      l.setAdditive(false);
      l.addAppender(appender);
    }
  }

  @After
  public void restoreLogs() {
    for (int i = 0; i < loggers.size(); i++) {
      loggers.get(i).detachAppender(appender);
      loggers.get(i).setLevel(levels.get(i));
      loggers.get(i).setAdditive(true);
    }
  }

  /** The INFO lines that report a stop at the tolerance, cleared after reading. */
  private List<String> stops() {
    List<String> res = new ArrayList<String>();
    for (ILoggingEvent e : appender.list) {
      if (Level.INFO.equals(e.getLevel()) && e.getFormattedMessage().startsWith(STOP)) {
        res.add(e.getFormattedMessage());
      }
    }
    appender.list.clear();
    return res;
  }

  /** Ten periods of a sine of period W, computed point by point: NN distances are round-off. */
  private static double[] sine() {
    double[] s = new double[10 * W];
    for (int i = 0; i < s.length; i++) {
      s[i] = Math.sin(2 * Math.PI * i / W);
    }
    return s;
  }

  /** The first period of sine(), copied ten times: every NN distance is exactly 0. */
  private static double[] copiedSine() {
    double[] s = sine();
    for (int i = W; i < s.length; i++) {
      s[i] = s[i % W];
    }
    return s;
  }

  /** sine() with a bump at 230..239. */
  private static double[] sineWithBump() {
    double[] s = sine();
    for (int i = 230; i < 240; i++) {
      s[i] = s[i] + 0.8 * Math.sin(Math.PI * (i - 230) / 10);
    }
    return s;
  }

  private static DiscordRecords bruteForce(double[] s, int k) throws Exception {
    return BruteForceDiscordImplementation.series2BruteForceDiscords(s, W, k,
        new LargeWindowAlgorithm(), THRESHOLD);
  }

  private static DiscordRecords hotSax(double[] s, int k) throws Exception {
    return HOTSAXImplementation.series2Discords(s, k, W, 4, 4, NumerosityReductionStrategy.NONE,
        THRESHOLD, new Random(1));
  }

  @Test
  public void testToleranceValue() {
    assertEquals(1e-9, DiscordRecords.DISCORD_TOLERANCE, 0D);
  }

  @Test
  public void testRepeatedSineHasNoDiscord() throws Exception {
    double[] s = sine();
    DiscordRecords bf = bruteForce(s, 3);
    assertEquals("brute force: " + bf, 0, bf.getSize());
    assertEquals("brute force log lines", 1, stops().size());
    DiscordRecords hs = hotSax(s, 3);
    assertEquals("HOT-SAX: " + hs, 0, hs.getSize());
    assertEquals("HOT-SAX log lines", 1, stops().size());
  }

  /** Every NN distance is 0: HOT-SAX found no candidate before and stopped without a log line. */
  @Test
  public void testCopiedSineHasNoDiscordAndOneLogLine() throws Exception {
    double[] s = copiedSine();
    assertEquals(0, bruteForce(s, 3).getSize());
    assertEquals("brute force log lines", 1, stops().size());
    assertEquals(0, hotSax(s, 3).getSize());
    List<String> lines = stops();
    assertEquals("HOT-SAX log lines", 1, lines.size());
    assertTrue(lines.get(0), lines.get(0).contains("NN distance 0.0, below the tolerance 1.0E-9"));
  }

  /**
   * Asked for five, both searches return the two windows that hold the bump, 232 and 182 (which
   * holds 230 and 231 and lies outside 232's exclusion zone), and stop at the third candidate,
   * whose distance is round-off.
   */
  @Test
  public void testSineWithBumpGivesTheBumpWindowsOnly() throws Exception {
    double[] s = sineWithBump();
    DiscordRecords bf = bruteForce(s, 5);
    assertEquals("brute force: " + bf, 2, bf.getSize());
    assertEquals(232, bf.get(0).getPosition());
    assertEquals(182, bf.get(1).getPosition());
    assertTrue(bf.get(1).getNNDistance() > 0.3);
    List<String> lines = stops();
    assertEquals("brute force log lines", 1, lines.size());
    assertTrue(lines.get(0), lines.get(0).endsWith("; 2 discords found"));
    DiscordRecords hs = hotSax(s, 5);
    assertEquals("HOT-SAX: " + hs, 2, hs.getSize());
    for (int i = 0; i < 2; i++) {
      assertEquals(bf.get(i).getPosition(), hs.get(i).getPosition());
      assertEquals(bf.get(i).getNNDistance(), hs.get(i).getNNDistance(), 0D);
    }
    assertEquals("HOT-SAX log lines", 1, stops().size());
  }
}
