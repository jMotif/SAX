# SAX — time series symbolic discretization in Java

[![build](https://github.com/jMotif/SAX/actions/workflows/maven.yml/badge.svg)](https://github.com/jMotif/SAX/actions/workflows/maven.yml)
[![Maven Central](https://img.shields.io/maven-central/v/net.seninp/jmotif-sax)](https://central.sonatype.com/artifact/net.seninp/jmotif-sax)
[![coverage](https://codecov.io/github/jMotif/SAX/graph/badge.svg?branch=master)](https://codecov.io/github/jMotif/SAX?branch=master)
[![License](https://img.shields.io/github/license/jMotif/SAX)](LICENSE)

jmotif-sax is a Java library, with a command-line converter, that turns a numeric time series into a string with Symbolic Aggregate approXimation (SAX) [1]. On top of SAX it implements EMMA motif discovery [2], HOT-SAX discord (anomaly) discovery [3] and time series bitmaps [4]. It is released under [GPL-2.0-only](LICENSE).

**The jMotif SAX stack:** **jmotif-sax** (Java: SAX, HOT-SAX, EMMA) · [jmotif-gi](https://github.com/jMotif/GI) (Java: Sequitur, RePair) · [sax-vsm](https://github.com/jMotif/sax-vsm_classic) (Java: SAX-VSM) · [GrammarViz](https://github.com/GrammarViz2/grammarviz2_src) (Java: GUI, RRA) · [jmotif-R](https://github.com/jMotif/jmotif-R) (R) · [saxpy](https://github.com/seninp/saxpy) (Python) · [jmotif-conformance](https://github.com/jMotif/jmotif-conformance) (shared tests)

**Contents:** [Install](#install) · [Quick start](#quick-start) · [SAX in a nutshell](#sax-in-a-nutshell) · [API usage](#api-usage) · [Command line](#command-line-time-series-to-sax) · [GrammarViz](#variable-length-patterns-grammarviz) · [Cross-implementation alignment](#cross-implementation-alignment) · [Performance](#performance) · [Development](#development) · [What's new](#whats-new) · [References](#references) · [Citing this work](#citing-this-work)

## Install

From Maven Central (also on [GitHub Packages](https://github.com/jMotif/SAX/packages)):

```xml
<dependency>
  <groupId>net.seninp</groupId>
  <artifactId>jmotif-sax</artifactId>
  <version>2.1.0</version>
</dependency>
```

Gradle: `implementation("net.seninp:jmotif-sax:2.1.0")`

Requires Java 21 or newer.

Since 2.1.0, [JCommander](https://jcommander.org/) is an optional dependency: only the command-line tools (`SAXCLIConverter`, `TSBitmapPrinter`, `UCRdataBitmapPrinter`) need it. To run them from your own classpath, add `com.beust:jcommander:1.82`. The [executable jar](#building) includes it.

## Quick start

This class converts a time series to SAX words with a sliding window. It reads `src/resources/test-data/ecg0606_1.csv` (2,299 points), a path relative to the root of this repository:

```java
import java.util.*;
import net.seninp.jmotif.sax.*;
import net.seninp.jmotif.sax.alphabet.*;
import net.seninp.jmotif.sax.datastructure.*;
// the next four are for the fragments under API usage
import net.seninp.jmotif.sax.discord.*;
import net.seninp.jmotif.sax.motif.*;
import net.seninp.jmotif.sax.parallel.*;
import net.seninp.jmotif.sax.registry.*;

public class QuickStart {
  public static void main(String[] args) throws Exception {
    NormalAlphabet na = new NormalAlphabet();
    SAXProcessor sp = new SAXProcessor();

    double[] ts = TSProcessor.readFileColumn("src/resources/test-data/ecg0606_1.csv", 0, 0);

    // window 30, PAA 4, alphabet 3, EXACT numerosity reduction, z-normalization threshold 0.01
    SAXRecords res = sp.ts2saxViaWindow(ts, 30, 4, na.getCuts(3),
        NumerosityReductionStrategy.EXACT, 0.01);

    for (Integer idx : res.getAllIndices()) {
      System.out.println(idx + ", " + String.valueOf(res.getByIndex(idx).getPayload()));
    }
  }
}
```

It prints 716 lines, each a window's start index and its SAX word; without an SLF4J backend on the classpath, SLF4J also prints a "No SLF4J providers were found" warning to stderr. The first four lines:

```text
0, aabc
8, aacc
14, abcc
20, abcb
```

`readFileColumn(file, 0, 0)` reads column 0 of the file; the last argument limits the number of values read, and 0 reads them all. Each fragment under [API usage](#api-usage) compiles as the body of `main` in this class, with these imports.

## SAX in a nutshell

SAX transforms a sequence of real numbers (a time series) into a sequence of letters (a string). The illustration shows a time series of 128 points converted into a word of 8 letters:

![SAX in a nutshell](https://raw.githubusercontent.com/jMotif/SAX/master/src/resources/sax_transform.png)

For background, see the authors' pages, [SAX overview by Jessica Lin](https://web.archive.org/web/2021/http://cs.gmu.edu/~jessica/sax.htm) and [Eamonn Keogh's SAX page](https://www.cs.ucr.edu/~eamonn/SAX.htm), and the [SAX-VSM site](https://jmotif.github.io/sax-vsm_site/algorithm/sax/).

## API usage

Two classes do most of the work: [TSProcessor](https://github.com/jMotif/SAX/blob/master/src/main/java/net/seninp/jmotif/sax/TSProcessor.java) (reading, z-normalization, PAA) and [SAXProcessor](https://github.com/jMotif/SAX/blob/master/src/main/java/net/seninp/jmotif/sax/SAXProcessor.java) (conversion to SAX words). The examples read the same file as the Quick start.

### Discretizing a time series by chunking

```java
NormalAlphabet na = new NormalAlphabet();
SAXProcessor sp = new SAXProcessor();

double[] ts = TSProcessor.readFileColumn("src/resources/test-data/ecg0606_1.csv", 0, 0);

// whole series -> 10 PAA segments -> 10 letters from a 4-letter alphabet
SAXRecords res = sp.ts2saxByChunking(ts, 10, na.getCuts(4), 0.01);

System.out.println(res.getSAXString(""));
```

```text
bccbbccbbc
```

### Discretizing a time series via a sliding window

The [Quick start](#quick-start) is this conversion. `ts2saxViaWindow` takes the series, the window size, the PAA size, the breakpoints (the API calls them cuts: `getCuts`), the numerosity reduction strategy and the z-normalization threshold. `EXACT` drops a word identical to the last word kept, `MINDIST` drops a word whose MINDIST to the last word kept is zero (each letter equal or adjacent to the letter in the same position), and `NONE` keeps every word.

The Quick start's output matches the [command-line example](#command-line-time-series-to-sax). `getAllIndices()` returns the indexes sorted; `getIndexes()` returns them unordered.

### Multi-threaded discretization via a sliding window

The Quick start's conversion on 8 threads:

```java
double[] ts = TSProcessor.readFileColumn("src/resources/test-data/ecg0606_1.csv", 0, 0);

// same parameters as above, 8 threads
ParallelSAXImplementation ps = new ParallelSAXImplementation();
SAXRecords res;
try {
  res = ps.process(ts, 8, 30, 4, 3, NumerosityReductionStrategy.EXACT, 0.01);
}
finally {
  ps.shutdown(); // stops the worker pool; without it the JVM does not exit
}

for (Integer idx : res.getAllIndices()) {
  System.out.println(idx + ", " + String.valueOf(res.getByIndex(idx).getPayload()));
}
```

The result is identical to the single-threaded conversion. [Performance](#performance) has run times against the number of threads, measured in 2015.

### Motif (recurrent pattern) discovery

[EMMAImplementation](https://github.com/jMotif/SAX/blob/master/src/main/java/net/seninp/jmotif/sax/motif/EMMAImplementation.java) finds the most frequent fixed-length pattern with the EMMA algorithm:

```java
double[] series = TSProcessor.readFileColumn("src/resources/test-data/ecg0606_1.csv", 0, 0);

// motif length 100, similarity range 1.5, PAA 6, alphabet 4, z-normalization threshold 0.01
MotifRecord motif = EMMAImplementation.series2EMMAMotifs(series, 100, 1.5, 6, 4, 0.01);

System.out.println(motif);
```

```text
MotifRecord [location=1761, freq=26, occurrences=[139, 140, 141, 584, 585, 586, 730, 731, 732, 877, 878, 1021, 1166, 1313, 1314, 1462, 1463, 1464, 1611, 1612, 1613, 1907, 1908, 1909, 2194, 2195]]
```

[SAXRecords](https://github.com/jMotif/SAX/blob/master/src/main/java/net/seninp/jmotif/sax/datastructure/SAXRecords.java) gives a simpler count, the most frequent SAX words of a sliding-window conversion:

```java
double[] series = TSProcessor.readFileColumn("src/resources/test-data/ecg0606_1.csv", 0, 0);

Alphabet na = new NormalAlphabet();
SAXProcessor sp = new SAXProcessor();
SAXRecords saxData = sp.ts2saxViaWindow(series, 100, 3, na.getCuts(3),
    NumerosityReductionStrategy.EXACT, 0.01);

// the 10 most frequent SAX words
ArrayList<SAXRecord> motifs = saxData.getSimpleMotifs(10);
SAXRecord topMotif = motifs.get(0);

System.out.println("top motif " + String.valueOf(topMotif.getPayload()) + " seen "
    + topMotif.getIndexes().size() + " times.");
```

```text
top motif bbb seen 74 times.
```

### Discord (anomaly) discovery by brute-force search

[BruteForceDiscordImplementation](https://github.com/jMotif/SAX/blob/master/src/main/java/net/seninp/jmotif/sax/discord/BruteForceDiscordImplementation.java) compares every window with every other one. It serves as the reference in tests.

```java
double[] series = TSProcessor.readFileColumn("src/resources/test-data/ecg0606_1.csv", 0, 0);

// window 100, three discords, z-normalization threshold 0.01
DiscordRecords discords = BruteForceDiscordImplementation.series2BruteForceDiscords(series,
    100, 3, new LargeWindowAlgorithm(), 0.01);

for (DiscordRecord d : discords) {
  System.out.printf("discord at %d, NN distance %.6f%n", d.getPosition(), d.getNNDistance());
}
```

```text
discord at 430, NN distance 5.279080
discord at 318, NN distance 4.175756
discord at 2080, NN distance 2.392998
```

### Discord (anomaly) discovery with HOT-SAX

[HOTSAXImplementation](https://github.com/jMotif/SAX/blob/master/src/main/java/net/seninp/jmotif/sax/discord/HOTSAXImplementation.java) implements the HOT-SAX algorithm:

```java
double[] series = TSProcessor.readFileColumn("src/resources/test-data/ecg0606_1.csv", 0, 0);

// three discords; window 100, PAA 3, alphabet 3, NONE for exact search
DiscordRecords discords = HOTSAXImplementation.series2Discords(series, 3, 100, 3, 3,
    NumerosityReductionStrategy.NONE, 0.01);

for (DiscordRecord d : discords) {
  System.out.printf("discord at %d, NN distance %.6f%n", d.getPosition(), d.getNNDistance());
}
```

This prints the same three discords as the brute-force search. Brute force computes 12,215,790 distances to find them; HOT-SAX computed 353,044 in a run seeded with `new Random(0)`. The count depends on the random order in which HOT-SAX visits the windows; pass a `Random` to `series2Discords` to fix that order.

Use `NumerosityReductionStrategy.NONE` for an exact discord search. The other strategies can speed up the search but may change the result. The tests [TestDiscordDiscoveryNONE](https://github.com/jMotif/SAX/blob/master/src/test/java/net/seninp/jmotif/sax/discord/TestDiscordDiscoveryNONE.java) and [TestDiscordDiscoveryEXACT](https://github.com/jMotif/SAX/blob/master/src/test/java/net/seninp/jmotif/sax/discord/TestDiscordDiscoveryEXACT.java) show both searches side by side.

Brute force and HOT-SAX stop when the next discord's nearest-neighbor distance is below `DiscordRecords.DISCORD_TOLERANCE` (1e-9), and return the discords found so far: such a distance means the pattern repeats. Both throw `IllegalArgumentException` for a window below 1 or longer than the series, and for a discord count below 1.

### Time series bitmaps

The library also converts a time series to a bitmap following [4]. `SAXProcessor.ts2Shingles` counts the n-grams of letters (shingles) inside the SAX words of a sliding-window conversion. Two command-line tools in `net.seninp.jmotif.sax.bitmap` write the counts to a text file and the bitmap to a PNG: `TSBitmapPrinter` for one series and `UCRdataBitmapPrinter` for a file in the UCR format. Both refuse a table of more than 2^24 cells (alphabet size to the power of the shingle size). Each prints its options with `-h`:

```console
$ java -cp target/jmotif-sax-*-jar-with-dependencies.jar \
    net.seninp.jmotif.sax.bitmap.TSBitmapPrinter -h
```

Six datasets from the paper:

![Six "normal" datasets](https://raw.githubusercontent.com/jMotif/SAX/master/src/resources/bitmap/normal_datasets.png)

The same datasets as bigram frequency tables, colored with the Jet palette:

![Six "normal" datasets as bitmaps](https://raw.githubusercontent.com/jMotif/SAX/master/src/resources/bitmap/normal_datasets_bitmap.png)

The datasets clustered by their bigram frequencies (hierarchical clustering, average linkage, Euclidean distance):

![Six "normal" datasets clustered via bitmap](https://raw.githubusercontent.com/jMotif/SAX/master/src/resources/bitmap/normal_datasets_clustering.png)

### Input handling

* **NaN.** The `SAXProcessor` conversions, the discord and motif searches and `ParallelSAXImplementation.process` first replace the NaN values of their input series by linear interpolation (`TSProcessor.interpolateNaN`): a run of NaN gets a straight line between its neighbors, and NaN at either end take the nearest valid value. A series that holds only NaN throws `IllegalArgumentException`.
* **Infinity.** A series that holds `+Infinity` or `-Infinity` throws `IllegalArgumentException` before any imputation. The message names the first infinite value and its 0-based index: `series must be finite, got Inf at index 20`.
* **Flat windows.** A window whose standard deviation is below the z-normalization threshold z-normalizes to zeros, which map to the middle letter (`b` with alphabet size 3, `c` with 4).
* **Threshold.** The z-normalization threshold must be finite and greater than 0. Every method that takes a threshold throws `IllegalArgumentException` for 0, a negative value, NaN or infinity.
* **Low-level helpers.** The `TSProcessor` helpers (`znorm`, `paa` and the others) and `SAXWorker` do not impute: `znorm` turns a window that holds a NaN into zeros, and `paa` gives NaN for a segment that holds one. Call `TSProcessor.interpolateNaN` first when you use them directly.

## Command line: time series to SAX

The executable jar converts a time series (a single-column text file) to SAX words via a sliding window. Build it with `mvn package -P single` ([Building](#building)). Run without arguments, it prints the options:

```console
$ java -jar target/jmotif-sax-*-jar-with-dependencies.jar
Usage: <main class> [options]
  Options:
    --alphabet_size, -a
      SAX alphabet size
      Default: 3
  * --data, -d
      The input file name
    --help, -h
      Print this usage text
  * --out, -o
      The output file name
    --strategy
      SAX numerosity reduction strategy
      Default: EXACT
      Possible Values: [NONE, EXACT, MINDIST]
    --threads, -t
      number of threads to use
      Default: 1
    --threshold
      SAX normalization threshold, finite and > 0
      Default: 0.01
    --window_size, -w
      SAX sliding window size
      Default: 30
    --word_size, -p
      SAX PAA word size
      Default: 4
```

Options marked `*` are required. On an error the tool prints one `Error:` line to stderr, writes no output file and exits with code -10, which a shell on Linux reports as 246. For a wrong option it also prints the usage:

* `-d` or `-o` is missing;
* the threshold is 0, negative, NaN or infinite;
* the PAA size is below 1, or the alphabet size is outside 2 to 20;
* the window is longer than the series.

A series that holds an infinity or only NaN ([Input handling](#input-handling)) is reported the same way, with the usage. A file the tool cannot read or write gives the `Error:` line without the usage. The bitmap printers report errors the same way. An argument that starts with `@` is taken literally, not read as a file of arguments.

The output file lists each window's start index and its SAX word:

```console
$ java -jar target/jmotif-sax-*-jar-with-dependencies.jar \
    -d src/resources/test-data/ecg0606_1.csv -o test.txt
$ head -4 test.txt
0, aabc
8, aacc
14, abcc
20, abcb
```

The jar bundles no SLF4J backend, so SLF4J prints a "No SLF4J providers were found" warning to stderr; the conversion is unaffected.

## Variable-length patterns: GrammarViz

The motif and discord searches above work with a fixed window length. [GrammarViz](https://grammarviz2.github.io/grammarviz2_site/) ([source](https://github.com/GrammarViz2/grammarviz2_src), paper [6]) finds recurrent and anomalous patterns of variable length. It combines symbolic discretization, grammatical inference, and algorithmic (Kolmogorov) complexity, and runs in roughly linear time.

Its discord search, RRA [5], makes fewer distance calls than HOT-SAX: 49.3% to 97.5% fewer on the 14 series of Table 1 of [5]. Since jmotif-sax 2.0.3, HOT-SAX has the lower wall-clock time on every series of the [jmotif-conformance](https://github.com/jMotif/jmotif-conformance) benchmark (2026-12-03; re-run on 2026-12-18). RRA is exact over its candidate set; the candidates come from the grammar, so RRA can miss a discord that brute force finds.

GrammarViz 3.1.0 bundles jmotif-sax 2.1.0.

## Cross-implementation alignment

jmotif-sax 2.1.0, jmotif-R 1.4.0 and saxpy from 2.2.0 return the same SAX words and the same HOT-SAX and brute-force discords. On `ecg0606_1.csv`, on 2026-12-18, the three (saxpy at 2.4.0) gave the same words in five sliding-window conversions and the same discords in three searches of three discords each, with distances equal to the last bit; one conversion and one search ran on a copy of the series with NaN gaps. [jmotif-conformance](https://github.com/jMotif/jmotif-conformance) holds the cross-language tests. The shared conventions:

* z-normalization uses the population standard deviation (divide by `n`);
* PAA uses fractional segment boundaries;
* the breakpoints are the normal quantiles, each rounded to the nearest double; the three libraries hard-code the same values (here in `NormalAlphabet`, as 17-digit literals from [scripts/NormalCuts.py](scripts/NormalCuts.py), which uses mpmath);
* a value exactly on a breakpoint maps to the letter above it;
* discord search compares z-normalized subsequences, considers every window including the last (start `n - w`), and breaks distance ties by the lowest index.

Earlier releases can differ: up to jmotif-sax 2.0.3 the breakpoints for alphabet sizes 3 and 4 were rounded to 7 digits (in jmotif-R up to 1.3.3), so a letter can differ in rare windows; before 2.0.3 discord search skipped the last window (in jmotif-R before 1.3.3); and the other conventions date from 2.0.0. [CHANGELOG.md](CHANGELOG.md) has the details.

## Performance

The plot shows the run time of 20 parallel SAX conversions of [`300_signal1.txt`](https://raw.githubusercontent.com/jMotif/SAX/master/src/resources/test-data/300_signal1.txt) (536,976 points) against the number of threads, with sliding window 200, PAA size 11 and alphabet size 7, for the three numerosity reduction strategies. It was measured in October 2015, at about release 1.0.2. For HOT-SAX against brute force see [the distance counts](#discord-anomaly-discovery-with-hot-sax); for RRA against HOT-SAX see [GrammarViz](#variable-length-patterns-grammarviz).

![Run time of the parallel SAX conversion against the number of threads](https://raw.githubusercontent.com/jMotif/SAX/master/src/RCode/performance/profiling.png)

When the plot was made, only the MINDIST strategy discretized with NONE first and pruned second. Since 2.0.0 the parallel code does this for EXACT and MINDIST alike. The points for 7 and more threads may reflect uneven server load during the benchmark.

## Development

### Building

The build uses Maven and runs the tests. The `single` profile also builds an executable jar with all dependencies:

```console
$ mvn package -P single
```

This writes `target/jmotif-sax-<version>.jar` and `target/jmotif-sax-<version>-jar-with-dependencies.jar`.

### What's new

**2.1.0** (2026-12-06). Some results change, more inputs are errors, and a few methods behave differently:

* the breakpoints and the central lines (`getCentralCuts`) are the correctly rounded normal quantiles, and the MINDIST tables are computed from the breakpoints. A letter changes where a PAA value lies between an old and a new breakpoint;
* NaN values are imputed, a flat window z-normalizes to zeros, and the discord searches stop at `DISCORD_TOLERANCE` (see [Input handling](#input-handling) and [discord discovery](#discord-anomaly-discovery-with-hot-sax));
* more inputs throw `IllegalArgumentException`: a bad threshold, an infinite value in the series, and a bad window or discord count in the discord searches;
* the command-line tools reject bad options, bad data and files they cannot use (see [Command line](#command-line-time-series-to-sax)) and need JCommander, now an optional dependency; the bitmap printers cap the table size;
* `DiscordRecords.getMinDistance()` returns the smallest distance and `getTopHits(n)` the `n` largest (they returned the largest and the `n` smallest).

[CHANGELOG.md](CHANGELOG.md) lists every release, with dates, and the unreleased changes on master.

## References

[1] Lin, J., Keogh, E., Lonardi, S., Patel, P., *Finding Motifs in Time Series*, 2nd Workshop on Temporal Data Mining, at the 8th ACM SIGKDD International Conference on Knowledge Discovery and Data Mining, Edmonton, Alberta, Canada, 2002. https://web.archive.org/web/2021/http://cs.gmu.edu/~jessica/Lin_motif.pdf

[2] Patel, P., Keogh, E., Lin, J., Lonardi, S., *Mining motifs in massive time series databases*, 2002 IEEE International Conference on Data Mining (ICDM 2002), 370–377, 2002. https://doi.org/10.1109/ICDM.2002.1183925 ([PDF](https://web.archive.org/web/2021/http://www.cs.gmu.edu/~jessica/publications/motif_icdm02.pdf))

[3] Keogh, E., Lin, J., Fu, A., *HOT SAX: Efficiently Finding the Most Unusual Time Series Subsequence*, Fifth IEEE International Conference on Data Mining (ICDM'05), 226–233, 2005. https://doi.org/10.1109/ICDM.2005.79 ([longer version, PDF](https://www.cs.ucr.edu/~eamonn/HOT%20SAX%20%20long-ver.pdf))

[4] Kumar, N., Lolla, V.N., Keogh, E., Lonardi, S., Ratanamahatana, C.A., Wei, L., *Time-series Bitmaps: a Practical Visualization Tool for Working with Large Time Series Databases*, Proceedings of the 2005 SIAM International Conference on Data Mining, 531–535, 2005. https://doi.org/10.1137/1.9781611972757.55 ([author version, PDF](https://www.cs.ucr.edu/~eamonn/time_series_bitmaps.pdf))

[5] Senin, P., Lin, J., Wang, X., Oates, T., Gandhi, S., Boedihardjo, A.P., Chen, C., Frankenstein, S., *Time series anomaly discovery with grammar-based compression*, Proceedings of the 18th International Conference on Extending Database Technology (EDBT), 481–492, 2015. https://doi.org/10.5441/002/edbt.2015.42

[6] Senin, P., Lin, J., Wang, X., Oates, T., Gandhi, S., Boedihardjo, A.P., Chen, C., Frankenstein, S., *GrammarViz 3.0: Interactive Discovery of Variable-Length Time Series Patterns*, ACM Transactions on Knowledge Discovery from Data, 12(1), 1–28, 2018. https://doi.org/10.1145/3051126 ([technical report](https://github.com/csdl/techreports/blob/master/techreports/2017/17-04/17-04.pdf))

## Citing this work

If you use this implementation in academic work, please cite our GrammarViz 3.0 paper [6] ([BibTeX](https://raw.githubusercontent.com/jMotif/SAX/master/citation.bib)).

## Made with Aloha!
![Made with Aloha!](https://raw.githubusercontent.com/GrammarViz2/grammarviz2_src/master/src/resources/assets/aloha.jpg)
