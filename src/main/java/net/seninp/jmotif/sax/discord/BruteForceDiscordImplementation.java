package net.seninp.jmotif.sax.discord;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.seninp.jmotif.distance.EuclideanDistance;
import net.seninp.jmotif.sax.SAXException;
import net.seninp.jmotif.sax.SAXProcessor;
import net.seninp.jmotif.sax.TSProcessor;
import net.seninp.jmotif.sax.registry.SlidingWindowMarkerAlgorithm;
import net.seninp.jmotif.sax.registry.VisitRegistry;

/**
 * Implements SAX-based discord finder, i.e. HOT-SAX.
 *
 * @author psenin
 */
public class BruteForceDiscordImplementation {

  private static final Logger LOGGER = LoggerFactory.getLogger(BruteForceDiscordImplementation.class);

  private static TSProcessor tsProcessor = new TSProcessor();

  private static EuclideanDistance ed = new EuclideanDistance();

  /**
   * Brute force discord search implementation. BRUTE FORCE algorithm.
   *
   * @param series the data we work with.
   * @param windowSize the sliding window size.
   * @param discordCollectionSize the number of discords we look for.
   * @param marker the marker window algorithm implementation.
   * @param nThreshold the z-normalization threshold, finite and greater than 0.
   * @return discords; fewer than asked for, or none, when the remaining windows have no
   * non-overlapping neighbour, or when the best remaining one has an NN distance below
   * {@link DiscordRecords#DISCORD_TOLERANCE}. NaN values in the series are replaced first, by
   * {@link TSProcessor#interpolateNaN(double[])}.
   * @throws SAXException if the window is longer than the series (as HOT-SAX).
   * @throws IllegalArgumentException if the threshold is 0, negative, NaN or infinite, if the
   * number of discords is 0 or negative, if the series holds +Infinity or -Infinity, if a filled
   * NaN gap overflows to an infinity, or if every value of the series is NaN.
   * @throws Exception if error occurs.
   */
  public static DiscordRecords series2BruteForceDiscords(double[] series, Integer windowSize,
      int discordCollectionSize, SlidingWindowMarkerAlgorithm marker, double nThreshold)
      throws Exception {

    TSProcessor.checkNormalizationThreshold(nThreshold);
    DiscordRecords.checkDiscordsNumber(discordCollectionSize);
    series = TSProcessor.interpolateNaN(series);

    if (windowSize > series.length) {
      throw new SAXException("Unable to search for discords, window size " + windowSize
          + " is greater than the timeseries length " + series.length);
    }

    DiscordRecords discords = new DiscordRecords();

    // init new registry to the full length, but mark the positions past the last window start
    // (length-windowSize) as visited: every window 0..length-windowSize is a candidate, the last
    // one included (matches saxpy)
    //
    VisitRegistry globalTrackVisitRegistry = new VisitRegistry(series.length);
    if (windowSize > 1) {
      globalTrackVisitRegistry.markVisited(series.length - windowSize + 1, series.length);
    }

    int discordCounter = 0;

    while (discords.getSize() < discordCollectionSize) {

      LOGGER.debug("currently known discords: {} out of {}", discords.getSize(),
          discordCollectionSize);

      // mark start and number of iterations
      long start = System.currentTimeMillis();

      DiscordRecord bestDiscord = findBestDiscordBruteForce(series, windowSize,
          globalTrackVisitRegistry, nThreshold);
      bestDiscord.setPayload("#" + discordCounter);
      long end = System.currentTimeMillis();

      // if the discord is null we getting out of the search
      if (bestDiscord.getPosition() == -1) {
        LOGGER.debug("breaking the outer search loop, discords found: {} last seen discord: {}"
            + discords.getSize(), bestDiscord);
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
      marker.markVisited(globalTrackVisitRegistry, bestDiscord.getPosition(), windowSize);

      discordCounter++;
    }

    // done deal
    //
    return discords;
  }

  /**
   * Finds the best discord. BRUTE FORCE algorithm.
   *
   * @param series the data.
   * @param windowSize the SAX sliding window size.
   * @param globalRegistry the visit registry to use.
   * @param nThreshold the z-Normalization threshold value.
   * @return the best discord with respect to registry.
   * @throws Exception if error occurs.
   */
  private static DiscordRecord findBestDiscordBruteForce(double[] series, Integer windowSize,
      VisitRegistry globalRegistry, double nThreshold) throws Exception {

    long start = System.currentTimeMillis();

    long distanceCallsCounter = 0;

    double bestSoFarDistance = -1.0;
    int bestSoFarPosition = -1;

    VisitRegistry outerRegistry = globalRegistry.clone();

    int outerIdx = -1;
    while (-1 != (outerIdx = outerRegistry.getNextRandomUnvisitedPosition())) { // outer loop

      outerRegistry.markVisited(outerIdx);

      // imo this is a useless piece
      // check the global visits registry
      // if (globalRegistry.isVisited(outerIdx)) {
      // continue;
      // }

      double[] candidateSeq = tsProcessor
          .znorm(tsProcessor.subseriesByCopy(series, outerIdx, outerIdx + windowSize), nThreshold);
      double nearestNeighborDistance = Double.MAX_VALUE;
      // one slot per window start 0..length-windowSize, the last window included
      VisitRegistry innerRegistry = new VisitRegistry(series.length - windowSize + 1);

      int innerIdx;
      while (-1 != (innerIdx = innerRegistry.getNextRandomUnvisitedPosition())) { // inner loop
        innerRegistry.markVisited(innerIdx);

        if (Math.abs(outerIdx - innerIdx) >= windowSize) { // >= : non-overlapping
                                                           // (adjacent at exactly windowSize is
                                                           // valid; matches saxpy)

          double[] currentSubsequence = tsProcessor.znorm(
              tsProcessor.subseriesByCopy(series, innerIdx, innerIdx + windowSize), nThreshold);

          double dist = ed.earlyAbandonedDistance(candidateSeq, currentSubsequence,
              nearestNeighborDistance);

          distanceCallsCounter++;

          if ((!Double.isNaN(dist)) && dist < nearestNeighborDistance) {
            nearestNeighborDistance = dist;
          }
        }

      }

      // strictly larger NN distance, or exact tie with a smaller position
      // (deterministic lowest-index tie-break, matching saxpy); a window with no
      // non-overlapping neighbour keeps MAX_VALUE and is not a discord (as HOT-SAX)
      if (nearestNeighborDistance < Double.MAX_VALUE
          && (nearestNeighborDistance > bestSoFarDistance
              || (nearestNeighborDistance == bestSoFarDistance && outerIdx < bestSoFarPosition))) {
        bestSoFarDistance = nearestNeighborDistance;
        bestSoFarPosition = outerIdx;
        LOGGER.trace("discord updated: pos {}, dist {}", bestSoFarPosition, bestSoFarDistance);
      }

    }
    long firstDiscord = System.currentTimeMillis();

    LOGGER.debug("best discord found at {}, best distance: {}, in {} distance calls: {}",
        bestSoFarPosition, bestSoFarDistance,
        SAXProcessor.timeToString(start, firstDiscord), distanceCallsCounter);

    DiscordRecord res = new DiscordRecord(bestSoFarPosition, bestSoFarDistance);
    res.setLength(windowSize);
    res.setInfo("distance calls: " + distanceCallsCounter);
    return res;
  }

}
