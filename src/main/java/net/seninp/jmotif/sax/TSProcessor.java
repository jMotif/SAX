package net.seninp.jmotif.sax;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Implements algorithms for low-level data manipulation.
 * 
 * @author Pavel Senin
 * 
 */
public class TSProcessor {

  private static final Charset DEFAULT_CHARSET = StandardCharsets.UTF_8;

  /** The latin alphabet, lower case letters a-z. */
  public static final char[] ALPHABET = { 'a', 'b', 'c', 'd', 'e', 'f', 'g', 'h', 'i', 'j', 'k',
      'l', 'm', 'n', 'o', 'p', 'q', 'r', 's', 't', 'u', 'v', 'w', 'x', 'y', 'z' };

  // static block - we instantiate the logger
  //
  private static final Logger LOGGER = LoggerFactory.getLogger(TSProcessor.class);

  /**
   * Constructor.
   */
  public TSProcessor() {
    super();
  }

  /**
   * Reads timeseries from a file. Assumes that file has a single double value on every line.
   * Assigned timestamps are the line numbers.
   * 
   * @param filename The file to read from.
   * @param columnIdx The column index.
   * @param sizeLimit The number of lines to read, 0 == all.
   * @return data.
   * @throws IOException if error occurs.
   * @throws SAXException if error occurs.
   */
  public static double[] readFileColumn(String filename, int columnIdx, int sizeLimit)
      throws IOException, SAXException {

    // make sure the path exists
    Path path = Paths.get(filename);
    if (!(Files.exists(path))) {
      throw new SAXException("unable to load data - data source not found.");
    }

    BufferedReader br = new BufferedReader(
        new InputStreamReader(new FileInputStream(filename), "UTF-8"));

    return readTS(br, columnIdx, sizeLimit);
  }

  /**
   * Reads timeseries from a file. Assumes that file has a single double value on every line.
   * Assigned timestamps are the line numbers.
   * 
   * @param br The reader to use.
   * @param columnIdx The column index.
   * @param sizeLimit The number of lines to read, 0 == all.
   * @return data.
   * @throws IOException if error occurs.
   * @throws SAXException if error occurs.
   */
  public static double[] readTS(BufferedReader br, int columnIdx, int sizeLimit)
      throws IOException, SAXException {
    ArrayList<Double> preRes = new ArrayList<Double>();
    int lineCounter = 0;

    String line = null;
    while ((line = br.readLine()) != null) {
      String[] split = line.trim().split("\\s+");
      if (split.length <= columnIdx) {
        String message = "Unable to read data from column " + columnIdx;
        br.close();
        throw new SAXException(message);
      }
      String str = split[columnIdx];
      double num = Double.NaN;
      try {
        num = Double.valueOf(str);
      }
      catch (NumberFormatException e) {
        LOGGER.info("Skipping the row " + lineCounter + " with value \"" + str + "\"");
        continue;
      }
      preRes.add(num);
      lineCounter++;
      if ((0 != sizeLimit) && (lineCounter >= sizeLimit)) {
        break;
      }
    }
    br.close();
    double[] res = new double[preRes.size()];
    for (int i = 0; i < preRes.size(); i++) {
      res[i] = preRes.get(i);
    }
    return res;

  }

  /**
   * Read at least N elements from the one-column file.
   * 
   * @param dataFileName the file name.
   * @param loadLimit the load limit.
   * @return the read data or empty array if nothing to load.
   * @throws SAXException if error occurs.
   * @throws IOException if error occurs.
   */
  public double[] readTS(String dataFileName, int loadLimit) throws SAXException, IOException {

    Path path = Paths.get(dataFileName);
    if (!(Files.exists(path))) {
      throw new SAXException("unable to load data - data source not found.");
    }

    BufferedReader reader = Files.newBufferedReader(path, DEFAULT_CHARSET);

    return readTS(reader, 0, loadLimit);

  }

  /**
   * Finds the maximal value in timeseries.
   * 
   * @param series The timeseries.
   * @return The max value.
   */
  public double max(double[] series) {
    double max = Double.NEGATIVE_INFINITY;
    for (int i = 0; i < series.length; i++) {
      if (max < series[i]) {
        max = series[i];
      }
    }
    return max;
  }

  /**
   * Finds the minimal value in timeseries.
   * 
   * @param series The timeseries.
   * @return The min value.
   */
  public double min(double[] series) {
    double min = Double.POSITIVE_INFINITY;
    for (int i = 0; i < series.length; i++) {
      if (min > series[i]) {
        min = series[i];
      }
    }
    return min;
  }

  /**
   * Computes the mean value of timeseries.
   * 
   * @param series The timeseries.
   * @return The mean value.
   */
  public double mean(double[] series) {
    double res = 0D;
    int count = 0;
    for (double tp : series) {
      res += tp;
      count += 1;

    }
    if (count > 0) {
      return res / (double) count;
    }
    return Double.NaN;
  }

  /**
   * Computes the mean value of timeseries.
   * 
   * @param series The timeseries.
   * @return The mean value.
   */
  public double mean(int[] series) {
    double res = 0D;
    int count = 0;
    for (int tp : series) {
      res += (double) tp;
      count += 1;

    }
    if (count > 0) {
      return res / (double) count;
    }
    return Double.NaN;
  }

  /**
   * Computes the median value of timeseries.
   * 
   * @param series The timeseries.
   * @return The median value.
   */
  public double median(double[] series) {
    double[] clonedSeries = series.clone();
    Arrays.sort(clonedSeries);

    double median;
    if (clonedSeries.length % 2 == 0) {
      median = (clonedSeries[clonedSeries.length / 2]
          + (double) clonedSeries[clonedSeries.length / 2 - 1]) / 2;
    }
    else {
      median = clonedSeries[clonedSeries.length / 2];
    }
    return median;
  }

  /**
   * Compute the variance of timeseries.
   * 
   * @param series The timeseries.
   * @return The variance.
   */
  public double var(double[] series) {
    double res = 0D;
    double mean = mean(series);
    int count = 0;
    for (double tp : series) {
      res += (tp - mean) * (tp - mean);
      count += 1;
    }
    if (count > 0) {
      return res / (double) (count - 1);
    }
    return Double.NaN;
  }

  /**
   * Computes the population standard deviation in two passes: the mean, then the deviations from
   * it, with the corrected two-pass formula var = (sum(d^2) - sum(d)^2 / n) / n.
   *
   * @param series The timeseries.
   * @return the standard deviation, NaN for an empty series.
   */
  public double stDev(double[] series) {
    // Not the one-pass sqrt((n*sum(x^2) - sum(x)^2) / n^2): it cancels catastrophically and went
    // negative (sqrt gave NaN) on constant windows such as 7.7 or 3.3. The sum(d)^2 / n term
    // removes the rounding error of the mean; without it a constant window of about 1e12 or more
    // gets an SD above the usual 0.01 threshold. HOTSAXImplementation.WindowStats repeats this
    // arithmetic exactly; change both together.
    double mean = mean(series);
    double ss = 0D;
    double sumD = 0D;
    for (double tp : series) {
      double d = tp - mean;
      ss = ss + d * d;
      sumD = sumD + d;
    }
    // Population standard deviation (divide by n, not n-1). Matches the Matrix
    // Profile / MASS convention and the saxpy reference, and makes each
    // normalized window have empirical variance exactly 1 -- the assumption
    // behind SAX's equiprobable Gaussian breakpoints. (Aligned 2026-06; was
    // (len*(len-1)), i.e. sample std.)
    double len = (double) series.length;
    return Math.sqrt(Math.max(0D, (ss - sumD * sumD / len) / len));
  }

  /**
   * Checks a z-normalization threshold: it must be finite and greater than 0. Every rejected
   * value (0, a negative value, NaN, an infinity) gets the same message.
   *
   * @param normalizationThreshold the threshold to check.
   * @throws IllegalArgumentException if the threshold is 0, negative, NaN or infinite.
   */
  public static void checkNormalizationThreshold(double normalizationThreshold) {
    // !(t > 0) rather than t <= 0, so that NaN is rejected too
    if (!(normalizationThreshold > 0D) || Double.isInfinite(normalizationThreshold)) {
      throw new IllegalArgumentException(
          "normalization threshold must be finite and > 0, got " + normalizationThreshold);
    }
  }

  /**
   * Checks a raw series for infinite values. NaN passes: {@link #interpolateNaN(double[])}
   * replaces it. Every entry point that takes a raw series calls this before imputing.
   *
   * @param series the series to check.
   * @throws IllegalArgumentException with the message {@code series must be finite, got Inf at
   * index N} (or {@code -Inf}), N counted from 0, for the first infinite value.
   */
  public static void checkFinite(double[] series) {
    for (int i = 0; i < series.length; i++) {
      if (Double.isInfinite(series[i])) {
        throw notFinite(series[i], i);
      }
    }
  }

  private static IllegalArgumentException notFinite(double value, int index) {
    return new IllegalArgumentException("series must be finite, got "
        + (value > 0 ? "Inf" : "-Inf") + " at index " + index);
  }

  /**
   * Replaces NaN values by linear interpolation. The SAX conversions, discord searches and motif
   * searches call it on their input series before any other work.
   * <ul>
   * <li>A run of NaN between the valid values at {@code i0} and {@code i1} gets, at each
   * {@code k} in the run, {@code x[i0] + (x[i1] - x[i0]) * (k - i0) / (i1 - i0)}, evaluated in
   * that order in double precision. jmotif-R and saxpy use the same expression, so the three
   * libraries agree bit for bit.</li>
   * <li>NaN before the first valid value take that value; NaN after the last valid value take
   * that value.</li>
   * </ul>
   * Infinite values are rejected first, by {@link #checkFinite(double[])}. A filled value that
   * overflows to an infinity is rejected with the same message, naming the filled position: for
   * {@code {Double.MAX_VALUE, NaN, -Double.MAX_VALUE}}, {@code series must be finite, got -Inf at
   * index 1}.
   *
   * @param series the series; it is not modified.
   * @return a new array with every NaN replaced; a copy of the series if it has none, an empty
   * array for an empty series.
   * @throws IllegalArgumentException if the series holds +Infinity or -Infinity, if a filled value
   * overflows to an infinity, or if every value of a non-empty series is NaN.
   */
  public static double[] interpolateNaN(double[] series) {
    checkFinite(series);
    double[] res = series.clone();
    int n = res.length;
    int first = 0;
    while (first < n && Double.isNaN(res[first])) {
      first++;
    }
    if (first == n) {
      if (n > 0) {
        throw new IllegalArgumentException(
            "unable to impute NaN: all " + n + " values of the series are NaN");
      }
      return res;
    }
    for (int k = 0; k < first; k++) {
      res[k] = res[first];
    }
    int i0 = first; // the last valid value seen
    for (int i1 = first + 1; i1 < n; i1++) {
      if (!Double.isNaN(res[i1])) {
        double x0 = res[i0];
        double x1 = res[i1];
        for (int k = i0 + 1; k < i1; k++) {
          res[k] = x0 + (x1 - x0) * (double) (k - i0) / (double) (i1 - i0);
          // finite neighbours can still overflow, e.g. x1 - x0 for MAX_VALUE and -MAX_VALUE
          if (Double.isInfinite(res[k])) {
            throw notFinite(res[k], k);
          }
        }
        i0 = i1;
      }
    }
    for (int k = i0 + 1; k < n; k++) {
      res[k] = res[i0];
    }
    return res;
  }

  /**
   * Z-Normalize routine.
   * 
   * @param series the input timeseries.
   * @param normalizationThreshold the z-normalization threshold, finite and greater than 0: a
   * series whose standard deviation is below it, or is NaN, z-normalizes to zeros.
   * @return Z-normalized time-series.
   * @throws IllegalArgumentException if the threshold is 0, negative, NaN or infinite.
   */
  public double[] znorm(double[] series, double normalizationThreshold) {
    checkNormalizationThreshold(normalizationThreshold);
    double[] res = new double[series.length];
    double sd = stDev(series);
    // !(sd >= t) rather than sd < t: a NaN SD (from a NaN or infinite value) counts as below
    // the threshold instead of dividing every value by NaN
    if (!(sd >= normalizationThreshold)) {
      // return series.clone();
      // return array of zeros
      return res;
    }
    double mean = mean(series);
    for (int i = 0; i < res.length; i++) {
      res[i] = (series[i] - mean) / sd;
    }
    return res;
  }

  /**
   * Approximate the timeseries using PAA. A segment that holds a NaN is approximated as NaN (the
   * mean of values that include a NaN is NaN); the SAX conversions impute NaN before they call
   * this method, see {@link #interpolateNaN(double[])}.
   * 
   * @param ts The timeseries to approximate.
   * @param paaSize The desired length of approximated timeseries.
   * @return PAA-approximated timeseries.
   * @throws SAXException if the PAA size is below 1 or greater than the timeseries length.
   * 
   */
  public double[] paa(double[] ts, int paaSize) throws SAXException {
    if (paaSize < 1) {
      throw new SAXException("PAA size must be > 0, got " + paaSize);
    }
    // fix the length
    int len = ts.length;
    if (len < paaSize) {
      throw new SAXException("PAA size can't be greater than the timeseries size.");
    }
    // check for the trivial case
    if (len == paaSize) {
      return Arrays.copyOf(ts, ts.length);
    }
    else {
      double[] paa = new double[paaSize];
      double pointsPerSegment = (double) len / (double) paaSize;
      double[] breaks = new double[paaSize + 1];
      for (int i = 0; i < paaSize + 1; i++) {
        breaks[i] = i * pointsPerSegment;
      }
      // The final break is paaSize * (len/paaSize), which should be exactly len
      // but in IEEE-754 often rounds to len + epsilon (e.g. 7*(29/7) =
      // 29.000000000000004). That makes floor(segEnd) == len for the last
      // segment, so fractionEnd collapses to ~1e-15 (zeroing the last sample)
      // and ceil(segEnd) == len + 1, an out-of-range read that today only works
      // because Arrays.copyOfRange silently zero-pads. Snap it to len so the
      // boundary is exact and in-range, matching the saxpy fractional PAA.
      breaks[paaSize] = len;

      for (int i = 0; i < paaSize; i++) {
        double segStart = breaks[i];
        double segEnd = breaks[i + 1];

        double fractionStart = Math.ceil(segStart) - segStart;
        double fractionEnd = segEnd - Math.floor(segEnd);

        int fullStart = Double.valueOf(Math.floor(segStart)).intValue();
        int fullEnd = Double.valueOf(Math.ceil(segEnd)).intValue();

        double[] segment = Arrays.copyOfRange(ts, fullStart, fullEnd);

        if (fractionStart > 0) {
          segment[0] = segment[0] * fractionStart;
        }

        if (fractionEnd > 0) {
          segment[segment.length - 1] = segment[segment.length - 1] * fractionEnd;
        }

        double elementsSum = 0.0;
        for (double e : segment) {
          elementsSum = elementsSum + e;
        }

        paa[i] = elementsSum / pointsPerSegment;

      }
      return paa;
    }
  }

  /**
   * Converts the timeseries into string using given cuts intervals. Useful for not-normal
   * distribution cuts.
   * 
   * @param vals The timeseries.
   * @param cuts The cut intervals.
   * @return The timeseries SAX representation.
   * @throws IllegalArgumentException if there are more cuts than the alphabet has letters for.
   */
  public char[] ts2String(double[] vals, double[] cuts) {
    checkCuts(cuts);
    char[] res = new char[vals.length];
    for (int i = 0; i < vals.length; i++) {
      res[i] = num2char(vals[i], cuts);
    }
    return res;
  }

  /**
   * Convert the timeseries into the index using SAX cuts.
   * 
   * @param series The timeseries to convert.
   * @param cuts The alphabet cuts.
   * @return SAX cuts indices.
   * @throws Exception if error occurs.
   */
  public int[] ts2Index(double[] series, double[] cuts) throws Exception {
    int[] res = new int[series.length];
    for (int i = 0; i < series.length; i++) {
      res[i] = num2index(series[i], cuts);
    }
    return res;
  }

  /**
   * Get mapping of a number to char.
   * 
   * @param value the value to map.
   * @param cuts the array of intervals.
   * @return character corresponding to numeric value.
   * @throws IllegalArgumentException if there are more cuts than the alphabet has letters for.
   */
  public char num2char(double value, double[] cuts) {
    checkCuts(cuts);
    int idx = 0;
    if (value >= 0) {
      idx = cuts.length;
      while ((idx > 0) && (cuts[idx - 1] > value)) {
        idx--;
      }
    }
    else {
      while ((idx < cuts.length) && (cuts[idx] <= value)) {
        idx++;
      }
    }
    return ALPHABET[idx];
  }

  /**
   * Checks that every interval the cuts make has a letter: n cuts make n + 1 intervals, and
   * {@link #ALPHABET} has 26 letters. More cuts ended in ArrayIndexOutOfBoundsException.
   *
   * @param cuts the array of intervals.
   * @throws IllegalArgumentException if there are more than 25 cuts.
   */
  private static void checkCuts(double[] cuts) {
    if (cuts.length >= ALPHABET.length) {
      throw new IllegalArgumentException("at most " + (ALPHABET.length - 1) + " cuts ("
          + ALPHABET.length + " letters) are supported, got " + cuts.length);
    }
  }

  /**
   * Converts index into char.
   * 
   * @param idx The index value.
   * @return The char by index.
   */
  public char num2char(int idx) {
    return ALPHABET[idx];
  }

  /**
   * Get mapping of number to cut index.
   * 
   * @param value the value to map.
   * @param cuts the array of intervals.
   * @return character corresponding to numeric value.
   */
  public int num2index(double value, double[] cuts) {
    int count = 0;
    while ((count < cuts.length) && (cuts[count] <= value)) {
      count++;
    }
    return count;
  }

  /**
   * Extract subseries out of series.
   * 
   * @param series The series array.
   * @param start the fragment start.
   * @param end the fragment end.
   * @return The subseries.
   * @throws IndexOutOfBoundsException If error occurs.
   */
  public double[] subseriesByCopy(double[] series, int start, int end)
      throws IndexOutOfBoundsException {
    if ((start > end) || (start < 0) || (end > series.length)) {
      throw new IndexOutOfBoundsException("Unable to extract subseries, series length: "
          + series.length + ", start: " + start + ", end: " + String.valueOf(end - start));
    }
    return Arrays.copyOfRange(series, start, end);
  }

  /**
   * Prettyfies the timeseries for screen output.
   * 
   * @param series the data.
   * @param df the number format to use.
   * 
   * @return The timeseries formatted for screen output.
   */
  public String seriesToString(double[] series, NumberFormat df) {
    StringBuffer sb = new StringBuffer();
    sb.append('[');
    for (double d : series) {
      sb.append(df.format(d)).append(',');
    }
    sb.delete(sb.length() - 2, sb.length() - 1).append("]");
    return sb.toString();
  }

  /**
   * Normalizes data in interval 0-1 by min-max scaling: each value becomes (x - min) / (max -
   * min), so the minimum maps to 0 and the maximum to 1. NaN values are skipped for the minimum
   * and maximum and always stay NaN. When the other values have no range (a constant series, or
   * a single value) they map to 0, as znorm maps a flat series to zeros; an all-NaN series stays
   * all NaN, and an empty one gives an empty array. From 0.3.0 (the first release on Maven
   * Central with it is 0.3.3) to 2.0.3 this divided by the
   * maximum ({-1, 2} gave [-0.5, 1.0]).
   * 
   * @param data the dataset.
   * @return normalized dataset, a new array.
   */
  public double[] normOne(double[] data) {
    double[] res = new double[data.length];
    double min = min(data);
    double range = max(data) - min;
    // no range among the values that are not NaN (range 0, or -Infinity when all are NaN)
    boolean flat = !(range > 0);
    for (int i = 0; i < data.length; i++) {
      if (Double.isNaN(data[i])) {
        res[i] = Double.NaN;
      }
      else {
        res[i] = flat ? 0 : (data[i] - min) / range;
      }
    }
    return res;
  }

}
