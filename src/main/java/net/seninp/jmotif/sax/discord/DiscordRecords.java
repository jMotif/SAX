package net.seninp.jmotif.sax.discord;

import java.util.Iterator;
import java.util.List;
import net.seninp.util.SortedArrayList;

/**
 * The discord records collection.
 * 
 * @author Pavel Senin
 * 
 */
public class DiscordRecords implements Iterable<DiscordRecord> {

  /**
   * The smallest nearest-neighbour distance a reported discord may have. A best discord whose
   * distance is below it (strictly) means that the pattern repeats and the distance is round-off:
   * brute force and HOT-SAX report no discord then, and when several were asked for they stop and
   * return the ones found so far. jmotif-R and saxpy use the same value.
   */
  public static final double DISCORD_TOLERANCE = 1e-9;

  /**
   * Checks the number of discords asked for. Brute force and HOT-SAX call it before any other
   * work but the threshold check.
   *
   * @param discordsNumber the number of discords asked for.
   * @throws IllegalArgumentException if the number is 0 or negative.
   */
  static void checkDiscordsNumber(int discordsNumber) {
    if (discordsNumber < 1) {
      throw new IllegalArgumentException(
          "number of discords must be > 0, got " + discordsNumber);
    }
  }

  /**
   * Checks the window size against the series. Brute force and HOT-SAX call it after the threshold
   * and discord-count checks, before any other work.
   *
   * @param windowSize the sliding window size.
   * @param seriesLength the series length.
   * @throws IllegalArgumentException if the window size is below 1 or above the series length.
   */
  static void checkWindowSize(int windowSize, int seriesLength) {
    if (windowSize < 1 || windowSize > seriesLength) {
      throw new IllegalArgumentException("window size must be between 1 and the series length ("
          + seriesLength + "), got " + windowSize);
    }
  }

  /** Storage container. */
  private final SortedArrayList<DiscordRecord> discords;

  /**
   * Constructor.
   */
  public DiscordRecords() {
    this.discords = new SortedArrayList<DiscordRecord>();
  }

  /**
   * Add a new discord to the list.
   * 
   * @param discord The discord instance to add.
   */
  public void add(DiscordRecord discord) {
    this.discords.insertSorted(discord);
  }

  /**
   * Returns the top hits: the discords with the largest nearest-neighbour distances, the largest
   * first.
   * 
   * @param num The number of instances to return. If the number larger than the storage size -
   * returns the storage as is.
   * @return the top discord hits.
   */
  public List<DiscordRecord> getTopHits(Integer num) {
    if (num >= this.discords.size()) {
      return this.discords;
    }
    return this.discords.subList(0, num);
  }

  /**
   * Get the minimal distance found among all instances in the collection.
   * 
   * @return The smallest nearest-neighbour distance in the collection, -1 if it is empty.
   */
  public double getMinDistance() {
    if (this.discords.size() > 0) {
      return discords.get(this.discords.size() - 1).getNNDistance();
    }
    return -1D;
  }

  @Override
  public String toString() {
    StringBuffer sb = new StringBuffer(128);
    for (int i = 0; i < discords.size(); i++) {
      DiscordRecord record = discords.get(i);
      if (record.getPayload().isEmpty()) {
        sb.append("discord #" + i + " \"\", at " + record.getPosition()
            + " distance to closest neighbor: " + record.getNNDistance() + "\"\n");
      }
      else {
        sb.append("discord #" + i + " \"" + record.getPayload() + "\", at " + record.getPosition()
            + " distance to closest neighbor: " + record.getNNDistance() + ", info string: \""
            + record.getInfo() + "\"\n");
      }
    }
    return sb.toString();
  }

  @Override
  public Iterator<DiscordRecord> iterator() {
    return this.discords.iterator();
  }

  /**
   * Get the collection size.
   * 
   * @return the discords collection size.
   */
  public int getSize() {
    return this.discords.size();
  }

  /**
   * Get a discord record by its index.
   * 
   * @param i the index.
   * @return the discord record.
   */
  public DiscordRecord get(int i) {
    return this.discords.get(i);
  }
}
