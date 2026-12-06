package net.seninp.jmotif.sax.discord;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.seninp.jmotif.sax.NumerosityReductionStrategy;
import net.seninp.jmotif.sax.SAXProcessor;
import net.seninp.jmotif.sax.TSProcessor;
import net.seninp.jmotif.sax.alphabet.NormalAlphabet;
import net.seninp.jmotif.sax.datastructure.SAXRecord;
import net.seninp.jmotif.sax.datastructure.SAXRecords;
import net.seninp.jmotif.sax.registry.MagicArrayEntry;

/**
 * Implements HOTSAX discord discovery algorithm.
 *
 * @author psenin
 */
public class HOTSAXImplementation {

  private static TSProcessor tp = new TSProcessor();
  private static SAXProcessor sp = new SAXProcessor();

  private static final Logger LOGGER = LoggerFactory.getLogger(HOTSAXImplementation.class);

  /**
   * Hash-table backed implementation (in contrast to trie). Time series is converted into a
   * SAXRecords data structure first, Hash-table backed magic array created second. HOTSAX applied
   * third. Nearest neighbors are searched only among the subsequences which were produced by SAX
   * with specified numerosity reduction. Thus, if the strategy is EXACT or MINDIST, discords do not
   * match those produced by BruteForce or NONE.
   *
   * @param series The timeseries.
   * @param discordsNumToReport The number of discords to report.
   * @param windowSize SAX sliding window size.
   * @param paaSize SAX PAA value.
   * @param alphabetSize SAX alphabet size.
   * @param strategy the numerosity reduction strategy.
   * @param nThreshold the z-normalization threshold, finite and greater than 0.
   * @return The set of discords found within the time series, it may return less than asked for --
   * in this case, there are no more discords, or the best remaining one has an NN distance below
   * {@link DiscordRecords#DISCORD_TOLERANCE}. NaN values in the series are replaced first, by
   * {@link TSProcessor#interpolateNaN(double[])}.
   * @throws Exception if error occurs.
   * @throws IllegalArgumentException if the threshold is 0, negative, NaN or infinite, if the
   * number of discords is 0 or negative, if the window size is below 1 or above the series length
   * (up to 2.0.3 a longer window threw SAXException), if the series holds +Infinity or -Infinity,
   * if a filled NaN gap overflows to an infinity, or if every value of the series is NaN.
   */
  public static DiscordRecords series2Discords(double[] series, int discordsNumToReport,
      int windowSize, int paaSize, int alphabetSize, NumerosityReductionStrategy strategy,
      double nThreshold) throws Exception {
    // Historical behavior: an unseeded RNG drives the random-search visit order, so the search
    // trajectory (and distance-call count) varies run-to-run. The reported discords are
    // order-independent, so this does not change results -- only the trajectory.
    return series2Discords(series, discordsNumToReport, windowSize, paaSize, alphabetSize, strategy,
        nThreshold, new Random());
  }

  /**
   * Reproducible overload of
   * {@link #series2Discords(double[], int, int, int, int, NumerosityReductionStrategy, double)}
   * that takes an explicit {@link Random}. Pass a seeded {@code new Random(seed)} to make the
   * random-search visit order -- and hence the distance-call count / search trajectory --
   * reproducible. The reported discords are identical regardless of the RNG.
   *
   * @param series the timeseries.
   * @param discordsNumToReport num of discords to report.
   * @param windowSize SAX sliding window size.
   * @param paaSize SAX PAA value.
   * @param alphabetSize SAX alphabet size.
   * @param strategy the numerosity reduction strategy.
   * @param nThreshold the z-normalization threshold, finite and greater than 0.
   * @param rnd the random source for the random-search visit order.
   * @return The set of discords found within the time series.
   * @throws Exception if error occurs.
   * @throws IllegalArgumentException if the threshold is 0, negative, NaN or infinite, if the
   * number of discords is 0 or negative, if the window size is below 1 or above the series length
   * (up to 2.0.3 a longer window threw SAXException), if the series holds +Infinity or -Infinity,
   * if a filled NaN gap overflows to an infinity, or if every value of the series is NaN.
   */
  public static DiscordRecords series2Discords(double[] series, int discordsNumToReport,
      int windowSize, int paaSize, int alphabetSize, NumerosityReductionStrategy strategy,
      double nThreshold, Random rnd) throws Exception {

    // checks for the overload without rnd too, which delegates here
    TSProcessor.checkNormalizationThreshold(nThreshold);
    DiscordRecords.checkDiscordsNumber(discordsNumToReport);
    DiscordRecords.checkWindowSize(windowSize, series.length);
    series = TSProcessor.interpolateNaN(series);

    // fix the start time
    long start = System.currentTimeMillis();

    // get the SAX transform done
    NormalAlphabet normalA = new NormalAlphabet();
    SAXRecords sax = sp.ts2saxViaWindow(series, windowSize, paaSize, normalA.getCuts(alphabetSize),
        strategy, nThreshold);
    long saxEnd = System.currentTimeMillis();
    LOGGER.debug("discretized in {}, words: {}, indexes: {}",
        SAXProcessor.timeToString(start, saxEnd), sax.getRecords().size(),
        sax.getIndexes().size());

    // fill the array for the outer loop
    ArrayList<MagicArrayEntry> magicArray = new ArrayList<MagicArrayEntry>(sax.getRecords().size());
    for (SAXRecord sr : sax.getRecords()) {
      magicArray.add(new MagicArrayEntry(String.valueOf(sr.getPayload()), sr.getIndexes().size()));
    }
    long hashEnd = System.currentTimeMillis();
    LOGGER.debug("Magic array filled in : {}",
        SAXProcessor.timeToString(saxEnd, hashEnd));

    DiscordRecords discords = getDiscordsWithMagic(series, sax, windowSize, magicArray,
        discordsNumToReport, nThreshold, rnd);

    long end = System.currentTimeMillis();

    LOGGER.debug("{} discords found in {}", discords.getSize(),
        SAXProcessor.timeToString(start, end));

    return discords;
  }

  private static DiscordRecords getDiscordsWithMagic(double[] series, SAXRecords sax,
      int windowSize, ArrayList<MagicArrayEntry> magicArray, int discordCollectionSize,
      double nThreshold, Random rnd) throws Exception {

    // sort the candidates
    Collections.sort(magicArray);

    // resulting discords collection
    DiscordRecords discords = new DiscordRecords();

    // visit registry
    // (a capacity hint: the product overflowed int when many discords were asked for, and the
    // registry holds each position once)
    HashSet<Integer> visitRegistry = new HashSet<Integer>(
        (int) Math.min((long) windowSize * discordCollectionSize, series.length));

    // per-window mean and standard deviation, computed once for the whole search
    WindowStats stats = new WindowStats(series, windowSize);

    // we conduct the search until the number of discords is less than
    // desired
    //
    while (discords.getSize() < discordCollectionSize) {

      LOGGER.trace("currently known discords: {} out of {}", discords.getSize(),
          discordCollectionSize);

      long start = System.currentTimeMillis();
      DiscordRecord bestDiscord = findBestDiscordWithMagic(series, windowSize, sax, magicArray,
          visitRegistry, nThreshold, rnd, stats);
      long end = System.currentTimeMillis();

      // if the discord is null we getting out of the search
      if (bestDiscord.getPosition() == -1) {
        LOGGER.trace("breaking the outer search loop, discords found: {} last seen discord: {}",
            discords.getSize(), bestDiscord);
        break;
      }
      // a repeating pattern: the distance is round-off, not a discord
      if (bestDiscord.getNNDistance() < DiscordRecords.DISCORD_TOLERANCE) {
        LOGGER.info("stopping the discord search: the best remaining candidate, at {}, has the NN"
            + " distance {}, below the tolerance {}; {} discords found", bestDiscord.getPosition(),
            bestDiscord.getNNDistance(), DiscordRecords.DISCORD_TOLERANCE, discords.getSize());
        break;
      }

      bestDiscord.setInfo(
          "position " + bestDiscord.getPosition() + ", NN distance " + bestDiscord.getNNDistance()
              + ", elapsed time: " + SAXProcessor.timeToString(start, end)
              + ", " + bestDiscord.getInfo());
      LOGGER.debug("{}", bestDiscord.getInfo());

      // collect the result
      //
      discords.add(bestDiscord);

      // and maintain data structures
      //
      // global exclusion zone +/-(windowSize-1) around the found discord (loop
      // end is exclusive), matching saxpy.
      int markStart = bestDiscord.getPosition() - windowSize + 1;
      if (markStart < 0) {
        markStart = 0;
      }
      int markEnd = bestDiscord.getPosition() + windowSize;
      if (markEnd > series.length) {
        markEnd = series.length;
      }
      LOGGER.debug("marking as globally visited [{}, {}]", markStart, markEnd);
      for (int i = markStart; i < markEnd; i++) {
        visitRegistry.add(i);
      }

    }

    // done deal
    //
    return discords;
  }

  /**
   * This method reports the best found discord. Note, that this discord is approximately the best.
   * Due to the fuzzy-logic search with randomization and aggressive labeling of the magic array
   * locations.
   *
   * @param series The series we are looking for discord in.
   * @param windowSize The sliding window size.
   * @param sax The SAX data structure for the reference.
   * @param allWords The magic heuristics array.
   * @param discordRegistry The global visit array.
   * @param nThreshold The z-normalization threshold.
   * @return The best discord instance.
   * @throws Exception If error occurs.
   */
  private static DiscordRecord findBestDiscordWithMagic(double[] series, int windowSize,
      SAXRecords sax, ArrayList<MagicArrayEntry> allWords, HashSet<Integer> discordRegistry,
      double nThreshold, Random rnd, WindowStats stats) throws Exception {

    // prepare the visits array, note that there can't be more points to visit that in a SAX index
    int[] visitArray = new int[series.length];

    // per-candidate "already visited" marks, reused across candidates: the marked indices are
    // recorded in touched[] and cleared after each candidate (was a fresh HashSet<Integer>)
    boolean[] alreadyVisited = new boolean[series.length];
    int[] touched = new int[series.length];

    // init tracking variables
    int bestSoFarPosition = -1;
    double bestSoFarDistance = 0.0D;
    String bestSoFarWord = "";

    // discord search stats
    int iterationCounter = 0;
    int distanceCalls = 0;

    LOGGER.debug("iterating over {} entries", allWords.size());

    for (MagicArrayEntry currentEntry : allWords) {

      // look into that entry
      String currentWord = currentEntry.getStr();
      Set<Integer> occurrences = sax.getByWord(currentWord).getIndexes();

      // we shall iterate over these candidate positions first
      for (int currentPos : occurrences) {

        iterationCounter++;

        // make sure it is not a previously found discord passed through the parameters array
        //
        // note, that the discordRegistry contains the whole span of previously found discord,
        // not just it's position....
        //
        //
        if (discordRegistry.contains(currentPos)) {
          continue;
        }

        LOGGER.trace("conducting search for {} at {}, iteration {}", currentWord, currentPos,
            iterationCounter);

        // self-exclusion zone +/-(windowSize-1): the windows at exactly
        // +/-windowSize are non-overlapping and ARE valid NN candidates
        // (matches saxpy; previously this used +/-windowSize and excluded them).
        int markStart = Math.max(0, currentPos - windowSize + 1);
        int markEnd = Math.min(series.length - 1, currentPos + windowSize - 1);

        // all the candidates we are not going to try
        int touchedCount = 0;
        for (int i = markStart; i <= markEnd; i++) {
          alreadyVisited[i] = true;
          touched[touchedCount++] = i;
        }

        // fix the current subsequence trace
        double[] currentCandidateSeq = tp
            .znorm(tp.subseriesByCopy(series, currentPos, currentPos + windowSize), nThreshold);

        // let the search begin ..
        double nearestNeighborDist = Double.MAX_VALUE;
        boolean doRandomSearch = true;

        for (Integer nextOccurrence : occurrences) {

          // just in case there is an overlap
          int next = nextOccurrence;
          if (alreadyVisited[next]) {
            continue;
          }
          else {
            alreadyVisited[next] = true;
            touched[touchedCount++] = next;
          }

          // the distance; abandoned early once it cannot beat the current NN
          double dist = distance(currentCandidateSeq, series, next, stats, nThreshold,
              nearestNeighborDist);
          distanceCalls++;

          // keep track of best so far distance
          if (dist < nearestNeighborDist) {
            nearestNeighborDist = dist;
            LOGGER.trace(" ** current NN at {}, distance: {}, pos {}", nextOccurrence,
                nearestNeighborDist, currentPos);
          }
          if (dist < bestSoFarDistance) {
            LOGGER.trace(
                " ** abandoning the occurrences loop, distance {} is less than the best so far {}",
                dist, bestSoFarDistance);
            doRandomSearch = false;
            break;
          }

        }

        // check if we must continue with random neighbors

        if (doRandomSearch) {
          LOGGER.trace("starting random search");

          // init the visit array
          //
          int visitCounter = 0;
          int cIndex = 0;
          // every window start 0..length-windowSize, the last window included (matches saxpy)
          for (int i = 0; i <= series.length - windowSize; i++) {
            if (!alreadyVisited[i]) {
              visitArray[cIndex] = i;
              cIndex++;
            }
          }
          cIndex--;

          // shuffle the visit array (rnd is supplied by the caller; an unseeded Random preserves
          // the historical non-reproducible order, a seeded one makes the trajectory reproducible)
          //
          for (int i = cIndex; i > 0; i--) {
            int index = rnd.nextInt(i + 1);
            int a = visitArray[index];
            visitArray[index] = visitArray[i];
            visitArray[i] = a;
          }

          // while there are unvisited locations
          while (cIndex >= 0) {

            int randomPos = visitArray[cIndex];
            cIndex--;

            double dist = distance(currentCandidateSeq, series, randomPos, stats, nThreshold,
                nearestNeighborDist);
            distanceCalls++;

            // keep track
            if (dist < nearestNeighborDist) {
              LOGGER.trace(" ** current NN at {}, distance: {}", +randomPos, dist);
              nearestNeighborDist = dist;
            }

            // early abandoning of the search:
            // the current word is not discord, we have seen better
            if (dist < bestSoFarDistance) {
              nearestNeighborDist = dist;
              LOGGER.trace(" ** abandoning random visits loop, seen distance {} at iteration {}",
                  nearestNeighborDist, visitCounter);

              break;
            }

            visitCounter = visitCounter + 1;

          } // while inner loop

        } // end of random search loop

        // reset the marks for the next candidate
        for (int i = 0; i < touchedCount; i++) {
          alreadyVisited[touched[i]] = false;
        }

        // Update on a strictly larger NN distance, or on an exact tie with a
        // smaller position -- a deterministic lowest-index tie-break so the
        // result is independent of the (RNG-driven) visit order (matches saxpy).
        // The first candidate with a neighbour is taken even at distance 0, so that a series
        // whose every NN distance is 0 reaches the tolerance check instead of looking empty.
        if (nearestNeighborDist < Double.MAX_VALUE
            && (bestSoFarPosition == -1 || nearestNeighborDist > bestSoFarDistance
                || (nearestNeighborDist == bestSoFarDistance && currentPos < bestSoFarPosition))) {
          bestSoFarDistance = nearestNeighborDist;
          bestSoFarPosition = currentPos;
          bestSoFarWord = currentWord;
          LOGGER.debug("discord updated: pos {}, dist {}", bestSoFarPosition, bestSoFarDistance);
        }

        LOGGER.trace(" . . iterated {} times, best distance:  {} for a string {} at {}",
            iterationCounter, bestSoFarDistance, bestSoFarWord, bestSoFarPosition);

      } // outer loop inner part
    } // outer loop

    LOGGER.trace("Distance calls: {}", distanceCalls);
    DiscordRecord res = new DiscordRecord(bestSoFarPosition, bestSoFarDistance, bestSoFarWord);
    res.setLength(windowSize);
    res.setInfo("distance calls: " + distanceCalls);

    return res;

  }

  /**
   * Per-window mean and standard deviation, computed once per search with exactly the arithmetic
   * of {@link TSProcessor#mean(double[])} and {@link TSProcessor#stDev(double[])}, so that
   * {@code (x - mean) / sd} below reproduces {@link TSProcessor#znorm(double[], double)} bit for
   * bit without copying or allocating a window per distance call.
   */
  static final class WindowStats {
    final double[] mean;
    final double[] sd;

    WindowStats(double[] series, int windowSize) {
      int n = Math.max(0, series.length - windowSize + 1);
      this.mean = new double[n];
      this.sd = new double[n];
      double len = (double) windowSize;
      for (int i = 0; i < n; i++) {
        // corrected two-pass, as TSProcessor.stDev
        double sum = 0D;
        for (int j = i; j < i + windowSize; j++) {
          sum = sum + series[j];
        }
        double m = sum / len;
        double ss = 0D;
        double sumD = 0D;
        for (int j = i; j < i + windowSize; j++) {
          double d = series[j] - m;
          ss = ss + d * d;
          sumD = sumD + d;
        }
        this.mean[i] = m;
        this.sd[i] = Math.sqrt(Math.max(0D, (ss - sumD * sumD / len) / len));
      }
    }
  }

  /**
   * The Euclidean distance between a z-normalized subsequence and the z-normalized window of
   * {@code series} starting at {@code from}.
   *
   * <p>The sum is abandoned, returning {@link Double#POSITIVE_INFINITY}, once it provably exceeds
   * {@code nnDistance}, the caller's current nearest-neighbour distance. The search loop never
   * acts on such a distance (it neither lowers the NN distance nor beats the best-so-far, which
   * is never above it), so results and distance-call counts are unchanged. The 1e-9 relative
   * margin keeps rounding from abandoning a distance that would have tied or won.
   *
   * @param subseries The first subsequence -- ASSUMED TO BE Z-normalized.
   * @param series The series.
   * @param from the start of the second window.
   * @param stats per-window mean and standard deviation of {@code series}.
   * @param nThreshold z-Normalization threshold; not checked here, series2Discords checks it.
   * @param nnDistance the current nearest-neighbour distance ({@code Double.MAX_VALUE} if none).
   * @return the distance, or {@code Double.POSITIVE_INFINITY} if abandoned.
   */
  private static double distance(double[] subseries, double[] series, int from,
      WindowStats stats, double nThreshold, double nnDistance) {
    double limit = (nnDistance == Double.MAX_VALUE) ? Double.POSITIVE_INFINITY
        : nnDistance * nnDistance * (1D + 1e-9);
    double sd = stats.sd[from];
    double sum = 0D;
    if (!(sd >= nThreshold)) {
      // a flat window z-normalizes to all zeros (as TSProcessor.znorm does, NaN SD included)
      for (int i = 0; i < subseries.length; i++) {
        double tmp = subseries[i];
        sum = sum + tmp * tmp;
        if (sum > limit) {
          return Double.POSITIVE_INFINITY;
        }
      }
    }
    else {
      double mean = stats.mean[from];
      for (int i = 0; i < subseries.length; i++) {
        double tmp = subseries[i] - (series[from + i] - mean) / sd;
        sum = sum + tmp * tmp;
        if (sum > limit) {
          return Double.POSITIVE_INFINITY;
        }
      }
    }
    return Math.sqrt(sum);
  }

}
