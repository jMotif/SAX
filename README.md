# SAX — time series symbolic discretization in Java
[![build](https://github.com/jMotif/SAX/actions/workflows/maven.yml/badge.svg)](https://github.com/jMotif/SAX/actions/workflows/maven.yml)
[![Maven Central](https://img.shields.io/maven-central/v/net.seninp/jmotif-sax)](https://central.sonatype.com/artifact/net.seninp/jmotif-sax)
[![coverage](https://codecov.io/github/jMotif/SAX/graph/badge.svg?branch=master)](https://codecov.io/github/jMotif/SAX?branch=master)
[![License](https://img.shields.io/github/license/jMotif/SAX)](LICENSE)

A Java library that converts time series into strings with Symbolic Aggregate approXimation (SAX) [1] and builds on that representation: EMMA motif discovery [2], HOT-SAX discord (anomaly) discovery [3], and time series bitmaps [4]. It is released under [GPL v2.0](LICENSE).

**Also in:** R ([jmotif](https://cran.r-project.org/package=jmotif)) · Python ([saxpy](https://pypi.org/project/saxpy/)) — related: [GI](https://github.com/jMotif/GI), [SAX-VSM](https://github.com/jMotif/sax-vsm_classic), [GrammarViz](https://github.com/GrammarViz2/grammarviz2_src), [conformance tests](https://github.com/jMotif/jmotif-conformance)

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

From 2.1.0 the dependency no longer brings [JCommander](https://jcommander.org/), which only the
command-line tools (`SAXCLIConverter`, `TSBitmapPrinter`, `UCRdataBitmapPrinter`) use. To run them
from your own classpath, add `com.beust:jcommander:1.82` to it. The executable jar (see Building)
includes JCommander.

## SAX in a nutshell

SAX transforms a sequence of real numbers (a time series) into a sequence of letters (a string). The illustration shows a time series of 128 points converted into a word of 8 letters:

![SAX in a nutshell](https://raw.githubusercontent.com/jMotif/SAX/master/src/resources/sax_transform.png)

SAX is widely used in time series data mining. More about it on the authors' pages, [SAX overview by Jessica Lin](https://web.archive.org/web/2021/http://cs.gmu.edu/~jessica/sax.htm) and [Eamonn Keogh's SAX page](https://www.cs.ucr.edu/~eamonn/SAX.htm), and on the [SAX-VSM site](https://jmotif.github.io/sax-vsm_site/algorithm/sax/).

## Building

The build uses Maven. The `single` profile also builds an executable jar with all dependencies:

```
$ mvn package -P single
```

This writes `target/jmotif-sax-<version>.jar` and `target/jmotif-sax-<version>-jar-with-dependencies.jar`.

## Command line: time series to SAX

The executable jar converts a time series (a single-column text file) to SAX words via a sliding window. Run without arguments, it prints the options:

```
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

Options marked `*` are required. A missing `-d` or `-o`, a threshold of 0, a negative value, NaN or infinity, a PAA size below 1, an alphabet size outside 2 to 20, or a window longer than the series prints one `Error:` line and the usage on stderr, and the tool exits with a non-zero code. An argument that starts with `@` is taken literally, not read as a file of arguments.

The output file lists each window's start index and its SAX word:

```
$ java -jar target/jmotif-sax-*-jar-with-dependencies.jar \
    -d src/resources/test-data/ecg0606_1.csv -o test.txt
$ head -4 test.txt
0, aabc
8, aacc
14, abcc
20, abcb
```

The jar bundles no SLF4J backend, so SLF4J prints a "No SLF4J providers were found" warning to stderr; the conversion is unaffected.

## API usage

Two classes implement the end-to-end SAX workflow: [TSProcessor](https://github.com/jMotif/SAX/blob/master/src/main/java/net/seninp/jmotif/sax/TSProcessor.java) (time series functions) and [SAXProcessor](https://github.com/jMotif/SAX/blob/master/src/main/java/net/seninp/jmotif/sax/SAXProcessor.java) (discretization). The examples below read `src/resources/test-data/ecg0606_1.csv` (2,299 points) from this repository; the classes live in the `net.seninp.jmotif.sax` package and its `alphabet`, `datastructure`, `discord`, `motif`, `parallel`, and `registry` subpackages.

### Discretizing a time series by chunking

```java
NormalAlphabet na = new NormalAlphabet();
SAXProcessor sp = new SAXProcessor();

double[] ts = TSProcessor.readFileColumn("src/resources/test-data/ecg0606_1.csv", 0, 0);

// whole series -> 10 PAA segments -> 10 letters from a 4-letter alphabet
SAXRecords res = sp.ts2saxByChunking(ts, 10, na.getCuts(4), 0.01);

System.out.println(res.getSAXString(""));
```

prints `bccbbccbbc`.

### Discretizing a time series via a sliding window

```java
NormalAlphabet na = new NormalAlphabet();
SAXProcessor sp = new SAXProcessor();

double[] ts = TSProcessor.readFileColumn("src/resources/test-data/ecg0606_1.csv", 0, 0);

// window 30, PAA 4, alphabet 3, EXACT numerosity reduction, z-normalization threshold 0.01
SAXRecords res = sp.ts2saxViaWindow(ts, 30, 4, na.getCuts(3),
    NumerosityReductionStrategy.EXACT, 0.01);

for (Integer idx : res.getAllIndices()) {
  System.out.println(idx + ", " + String.valueOf(res.getByIndex(idx).getPayload()));
}
```

The output matches the command-line example above (`0, aabc`, `8, aacc`, `14, abcc`, ...). `getAllIndices()` returns the indexes sorted; `getIndexes()` returns them unordered.

The z-normalization threshold must be finite and greater than 0: a window whose standard deviation is below it z-normalizes to zeros (the middle letters). Every method that takes a threshold throws `IllegalArgumentException` for 0, a negative value, NaN or infinity.

The `SAXProcessor` conversions, the discord and motif searches and `ParallelSAXImplementation.process` first replace the NaN values of their input series by linear interpolation (`TSProcessor.interpolateNaN`): a run of NaN gets a straight line between its neighbours, and NaN at either end take the nearest valid value. A series of NaN only throws `IllegalArgumentException`, and so does a series that holds `+Infinity` or `-Infinity`, before any imputation; the message names the first one and its 0-based index (`series must be finite, got Inf at index 20`). The command-line tools print it as an `Error:` line. The `TSProcessor` helpers (`znorm`, `paa` and the others) and `SAXWorker` do not impute: `znorm` turns a window that holds a NaN into zeros, and `paa` gives NaN for a segment that holds one. Call `TSProcessor.interpolateNaN` first when you use them directly. Brute-force and HOT-SAX discord search report no discord whose nearest-neighbour distance is below `DiscordRecords.DISCORD_TOLERANCE` (1e-9): such a distance means the pattern repeats.

### Multi-threaded discretization via a sliding window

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

The result is identical to the single-threaded conversion.

### Motif (recurrent pattern) discovery

[EMMAImplementation](https://github.com/jMotif/SAX/blob/master/src/main/java/net/seninp/jmotif/sax/motif/EMMAImplementation.java) finds the most frequent fixed-length pattern with the EMMA algorithm:

```java
double[] series = TSProcessor.readFileColumn("src/resources/test-data/ecg0606_1.csv", 0, 0);

// motif length 100, similarity range 1.5, PAA 6, alphabet 4, z-normalization threshold 0.01
MotifRecord motif = EMMAImplementation.series2EMMAMotifs(series, 100, 1.5, 6, 4, 0.01);

System.out.println(motif);
```

```
MotifRecord [location=1761, freq=26, occurrences=[139, 140, 141, 584, 585, 586, 730, 731, 732, 877, 878, 1021, 1166, 1313, 1314, 1462, 1463, 1464, 1611, 1612, 1613, 1907, 1908, 1909, 2194, 2195]]
```

[SAXRecords](https://github.com/jMotif/SAX/blob/master/src/main/java/net/seninp/jmotif/sax/datastructure/SAXRecords.java) returns the most frequent SAX words:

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

prints `top motif bbb seen 74 times.`

### Discord (anomaly) discovery by brute-force search

[BruteForceDiscordImplementation](https://github.com/jMotif/SAX/blob/master/src/main/java/net/seninp/jmotif/sax/discord/BruteForceDiscordImplementation.java) compares every window with every other one. It serves as the reference in tests: HOT-SAX with the `NONE` strategy finds the same discords.

```java
double[] series = TSProcessor.readFileColumn("src/resources/test-data/ecg0606_1.csv", 0, 0);

// window 100, three discords, z-normalization threshold 0.01
DiscordRecords discords = BruteForceDiscordImplementation.series2BruteForceDiscords(series,
    100, 3, new LargeWindowAlgorithm(), 0.01);

for (DiscordRecord d : discords) {
  System.out.printf("discord at %d, NN distance %.6f%n", d.getPosition(), d.getNNDistance());
}
```

```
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

prints the same three discords as the brute-force search, with far fewer distance computations.

Use `NumerosityReductionStrategy.NONE` for an exact discord search. The other strategies can speed up the search but may change the result. The tests [TestDiscordDiscoveryNONE](https://github.com/jMotif/SAX/blob/master/src/test/java/net/seninp/jmotif/sax/discord/TestDiscordDiscoveryNONE.java) and [TestDiscordDiscoveryEXACT](https://github.com/jMotif/SAX/blob/master/src/test/java/net/seninp/jmotif/sax/discord/TestDiscordDiscoveryEXACT.java) show both searches side by side.

## Time series bitmaps

The library also converts a time series to a bitmap following [4]. Here are six datasets from the paper:

![Six "normal" datasets](https://raw.githubusercontent.com/jMotif/SAX/master/src/resources/bitmap/normal_datasets.png)

converted into bigram frequency tables and colored with the Jet palette:

![Six "normal" datasets as bitmaps](https://raw.githubusercontent.com/jMotif/SAX/master/src/resources/bitmap/normal_datasets_bitmap.png)

and then clustered (`hc`, `ave`) by their bigram frequencies (`euclidean`):

![Six "normal" datasets clustered via bitmap](https://raw.githubusercontent.com/jMotif/SAX/master/src/resources/bitmap/normal_datasets_clustering.png)

## Threaded performance

The plot shows the speedup of the parallel SAX conversion on [`300_signal1.txt`](https://raw.githubusercontent.com/jMotif/SAX/master/src/resources/test-data/300_signal1.txt), a series of 536,976 points, with sliding window 200, PAA size 11, alphabet size 7, and three numerosity reduction strategies.

With the MINDIST strategy the parallel code discretizes with NONE first and prunes second. The points for 7 and more CPUs may reflect uneven server load during the benchmark.

![Performance plot](https://raw.githubusercontent.com/jMotif/SAX/master/src/RCode/performance/profiling.png)

## Variable-length patterns: GrammarViz

The motif and discord searches above work with a fixed window length. [GrammarViz](https://grammarviz2.github.io/grammarviz2_site/) ([TKDD 2018 paper](https://doi.org/10.1145/3051126), [source](https://github.com/GrammarViz2/grammarviz2_src)) finds recurrent and anomalous patterns of variable length. It combines symbolic discretization, grammatical inference, and algorithmic (Kolmogorov) complexity, and runs in roughly linear time; on many series it is faster than HOT-SAX, but its results are not guaranteed to be exact. GrammarViz 3.0.7 is built on jmotif-sax 2.0.3.

## Cross-implementation alignment

jmotif-sax 2.1.0, jmotif-R 1.4.0 and saxpy 2.2.0 (the last two to be released) return the same SAX words and the same HOT-SAX and brute-force discords, to floating-point precision. Earlier releases can differ: jmotif 1.3.3 for R, on CRAN, still rounds the cuts for alphabet sizes 3 and 4 to 7 digits, as jmotif-sax did up to 2.0.3. The shared conventions:

* z-normalization uses the population standard deviation (divide by `n`);
* PAA uses fractional segment boundaries;
* a value exactly on a breakpoint maps to the symbol above the cut;
* discord search compares z-normalized subsequences and breaks distance ties by the lowest index;
* the breakpoints are the normal quantiles, each the double nearest the exact value; this library, jmotif-R 1.4.0 and saxpy 2.2.0 (to be released) hard-code the same doubles (`NormalAlphabet` holds them as 17-digit literals from [scripts/NormalCuts.py](scripts/NormalCuts.py), which computes them with mpmath; releases up to 2.0.3 rounded the cuts for alphabet sizes 3 and 4 to 7 digits, so a letter can differ in rare windows).

Because of these conventions, SAX words for values near a breakpoint, and discord positions, may differ from releases before 2.0.0. Since jmotif-sax 2.0.3, discord search also considers the last window (start `n - w`), as saxpy does; earlier releases skip it, so a discord at the end of the series, or one whose nearest neighbor is the last window, can differ. jmotif 1.3.3 for R, on CRAN since 2026-12-04, has the same fix; 1.3.2 and earlier skip the last window. [jmotif-conformance](https://github.com/jMotif/jmotif-conformance) holds the cross-language tests.

## What's new

2.1.0 (2026-12-06). Some results change, more inputs are errors, and a few methods behave differently; [CHANGELOG.md](CHANGELOG.md) has the details:

* the breakpoints and central lines are the correctly rounded normal quantiles, and the MINDIST tables are computed from the breakpoints; jmotif-R 1.4.0 and saxpy 2.2.0 (to be released) hold the same breakpoints. A letter changes where a PAA value lies between an old and a new cut;
* NaN values are imputed by linear interpolation, a flat window z-normalizes to zeros, and the discord searches stop before a discord with a nearest-neighbour distance below `DISCORD_TOLERANCE` (1e-9);
* a threshold that is not finite and > 0, an infinite value, and in the discord searches a window below 1 or longer than the series or a discord count below 1 throw `IllegalArgumentException`;
* the command-line tools print one `Error:` line and exit -10 for a bad option, a bad value in the data or a file they cannot use, and the bitmap printers refuse alphabet size ^ shingle size above 2^24;
* `DiscordRecords.getMinDistance()` and `getTopHits(n)` return the smallest distance and the `n` largest, and jcommander is an optional dependency.

[CHANGELOG.md](CHANGELOG.md) lists every release, with dates, and the unreleased changes on master.

### Earlier releases

`2.0.3` (2026-12-03), no public API changes
  * HOT-SAX and brute-force discord search consider the last window (start `n - w`), which was skipped both as a candidate and as a nearest neighbor; brute-force self-match exclusion is `|i - j| < w`, as in HOT-SAX, jmotif-R and saxpy. Results match saxpy's exact brute force on 300 random-walk cases.
  * HOT-SAX is about 3× faster: per-window mean and standard deviation are computed once, with the same arithmetic, so discords, NN distances and distance-call counts are unchanged.

`2.0.2` (2026-07-22)
  * a PMD and SpotBugs static-analysis gate (`-Pquality`), and fixes for the resource leaks it found
  * the `approximationDistance` z-normalization threshold behaves as in `znorm()`; `TSProcessor` no longer boxes values; `logback-classic` is test-scope only

`2.0.1`
  * maintenance release bundling post-2.0.0 fixes: parallel SAX pool reuse and `shutdown()`, stricter error handling on cancel/interrupt, Maven dependency scopes, JaCoCo 0.8.15, SLF4J 2.0.9 / Logback 1.3.14
  * cross-implementation checks live in [jmotif-conformance](https://github.com/jMotif/jmotif-conformance)

`2.0.0`
  * **the build now targets Java 21** (was Java 8); consumers need a JDK 21 or newer. Plugins refreshed (compiler 3.13, surefire 3.2.5, JaCoCo 0.8.15) and the CI/publish workflows updated to a 21/25 matrix
  * z-normalization aligned to the *population* standard deviation (divide by `n`), matching the saxpy reference; SAX words for values close to a Gaussian breakpoint may differ from earlier releases
  * HOT-SAX and brute-force discord search now compute distances on z-normalized subsequences, break ties by the lowest index, and exclude the trivial-match neighborhood of `±(windowSize - 1)`; reported discord positions/distances may differ from earlier releases
  * EMMA correctness fixes: removed an unsound early stop and added deterministic tie-breaking
  * parallel SAX: fixed an order-dependent seam merge and a single-thread crash; the result now matches the single-threaded conversion exactly

`1.2.0`
  * maintenance release: SLF4J 1.7.32, Logback 1.2.10, JUnit 4.13.2, JCommander 1.78; CI moved from Travis CI to GitHub Actions. `1.1.5`, tagged the day before, was not published to Maven Central

`1.1.4`
  * fixing EMMA for a case of "tie": choosing a motif with the smallest variance

`1.1.3`
  * adding an EMMA implementation with a *fake* ADM
  * some old code optimization (breaking some APIs)

`1.1.2`
  * maintenance release; most of the changes are in the shingling routines, fitting its API for other projects

`1.1.1`
  * HOT-SAX implementation parameters bug fix

`1.1.0`
  * z-normalization of a series whose SD is below the threshold now yields zeros
  * [GrammarViz 3.0](https://github.com/GrammarViz2/grammarviz2_src) release

`1.0.10`
  * shingling/bitmap CLI fixes
  * SAX via chunking fixes: proper symbol indexes computed (thanks s-mckay!)

`1.0.9`
  * fixed the error with the discord size computation
  * changed HOT-SAX and brute-force behavior by adding z-normalization to the distance computation routine

`1.0.8`
  * added shingling

`1.0.7`
  * logback dependencies removed

`1.0.5 - 1.0.6`
  * added discretization approximation error computation for the GrammarViz 3.0 work

`1.0.4`
  * fixed SAX transform via sliding window, last window is now added

`1.0.3`
  * improved PAA performance

`1.0.1 - 1.0.2`
  * more tests, bug fixes, CI

`0.0.1 - 1.0.0`
  * cleaning up the old JMotif code and decoupling the SAX code from the rest

## References

[1] Lin, J., Keogh, E., Patel, P., and Lonardi, S.,
[*Finding Motifs in Time Series*](https://web.archive.org/web/2021/http://cs.gmu.edu/~jessica/Lin_motif.pdf),
The 2nd Workshop on Temporal Data Mining, the 8th ACM Int'l Conference on KDD (2002)

[2] Patel, P., Keogh, E., Lin, J., Lonardi, S.,
[*Mining Motifs in Massive Time Series Databases*](https://web.archive.org/web/2021/http://www.cs.gmu.edu/~jessica/publications/motif_icdm02.pdf),
In Proc. ICDM (2002)

[3] Keogh, E., Lin, J., Fu, A.,
[*HOT SAX: Efficiently finding the most unusual time series subsequence*](https://www.cs.ucr.edu/~eamonn/HOT%20SAX%20%20long-ver.pdf),
In Proc. ICDM (2005)

[4] Kumar, N., Lolla, V.N., Keogh, E.J., Lonardi, S. and Chotirat (Ann) Ratanamahatana,
[*Time-series Bitmaps: a Practical Visualization Tool for Working with Large Time Series Databases*](https://www.cs.ucr.edu/~eamonn/time_series_bitmaps.pdf), In SDM 2005 Apr 21 (pp. 531-535).

## Citing this work

If you use this implementation in academic work, please cite our [GrammarViz 3.0 paper](https://doi.org/10.1145/3051126):

[[Citation]](https://raw.githubusercontent.com/jMotif/SAX/master/citation.bib) Senin, P., Lin, J., Wang, X., Oates, T., Gandhi, S., Boedihardjo, A.P., Chen, C., Frankenstein, S., [*GrammarViz 3.0: Interactive Discovery of Variable-Length Time Series Patterns*](https://github.com/csdl/techreports/blob/master/techreports/2017/17-04/17-04.pdf), ACM Trans. Knowl. Discov. Data, February 2018.

## Made with Aloha!
![Made with Aloha!](https://raw.githubusercontent.com/GrammarViz2/grammarviz2_src/master/src/resources/assets/aloha.jpg)
