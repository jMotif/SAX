# Changelog

All notable changes to jmotif-sax are documented here.
This project adheres to [Semantic Versioning](https://semver.org/).
Dates are those of the release tags. The entries before 2.0.0 summarize the release
history kept in the README.

## [Unreleased]

### Build
- **Version:** master is now `2.0.4-SNAPSHOT`. It carried the released version `2.0.3`
  after the release, so a `mvn install` from master put unreleased code into the local
  repository under the released coordinates (SAX-22).

## [2.0.3] — 2026-12-03

### Fixed
- **Discords:** HOT-SAX and brute-force search now consider the last window (start
  `n - w`); it was skipped as a candidate and as a nearest neighbour, so a discord at
  the series tail, or one whose true neighbour is the tail window, came out wrong.
  Brute-force self-match exclusion is now `|i - j| < w` (was `<= w`), the same as
  HOT-SAX, jmotif-R and saxpy. Results now match saxpy's exact brute force on 300
  random-walk cases (was 8 HOT-SAX and 17 brute-force mismatches).

### Changed
- **HOT-SAX performance:** distances no longer copy and z-normalize each candidate
  window per call: per-window mean and SD are precomputed once, using the same
  arithmetic as `TSProcessor`, and the sum uses primitives. Early abandoning
  stops at the running nearest-neighbour distance. Discords, NN distances and
  distance-call counts are bit-identical to the previous code; search is ~3x faster.

## [2.0.2] — 2026-07-22

Maintenance and quality release on top of **2.0.1**. No public API changes.

### Changed
- **Build:** added a **PMD + SpotBugs** static-analysis quality gate (`-Pquality`); fixed
  resource leaks surfaced by the gate.
- **Dependencies:** `logback-classic` is now **test** scope only (runtime logging is the
  caller's responsibility).
- **Logging:** removed dead commented-out debug prints in `SAXProcessor`, `SAXWorker`, and
  `HOTSAXImplementation`.

### Fixed
- **`approximationDistance` z-norm threshold** is now consistent with `znorm()` (same
  `n_threshold` semantics).

### Performance
- **`TSProcessor` mean/var/stDev:** avoid `Integer` boxing in hot paths (#24).

### Docs
- README cross-links to GrammarViz 3.0 and the jMotif stack; badge URLs updated.

## [2.0.1] — 2026-07-09

Stack alignment release: depends on the 2.0.0 cross-implementation convention set
(population z-norm, fractional PAA, on-breakpoint symbol above the cut, z-normed discord
distance, lowest-index tie-break). Published to Maven Central.

## [2.0.0] — 2026-06-26

First release of the aligned 2.x line. See git tag `jmotif-sax-2.0.0` and the
[jmotif-conformance](https://github.com/jMotif/jmotif-conformance) golden tests for
behavioral details shared with saxpy and jmotif-R.

(This entry was dated 2026-06-30, the day the GitHub release page was created; the tag
and the Maven Central upload are dated 2026-06-26.)

## [1.2.0] — 2021-12-28

- Maintenance release: SLF4J 1.7.32, Logback 1.2.10, JUnit 4.13.2, JCommander 1.78.
- CI moved from Travis CI to GitHub Actions; releases go to Maven Central through OSSRH,
  with a Javadoc jar.

## [1.1.5] — 2021-12-27

- Tagged and released on GitHub only; not published to Maven Central. 1.2.0 supersedes it.

## [1.1.4] — 2018-01-21

- EMMA: on a tie, choose the motif with the smallest variance.

## [1.1.3] — 2018-01-12

- Added an EMMA implementation with a *fake* ADM.
- Optimized some old code; some APIs changed.

## [1.1.2] — 2017-02-19

- Maintenance release; most changes are in the shingling routines, whose API was fitted
  to other projects.

## [1.1.1] — 2016-09-22

- Fixed a HOT-SAX parameter bug.

## [1.1.0] — 2016-08-31

- z-normalization of a series whose SD is below the threshold yields zeros.
- Released with [GrammarViz 3.0](https://github.com/GrammarViz2/grammarviz2_src).

## [1.0.10] — 2016-08-26

- Shingling and bitmap CLI fixes.
- SAX via chunking computes the right symbol indexes (thanks s-mckay!).

## [1.0.9] — 2016-08-22

- Fixed the discord size computation.
- HOT-SAX and brute-force search z-normalize subsequences in the distance computation.

## [1.0.8] — 2016-08-06

- Added shingling.

## [1.0.7] — 2016-03-10

- Removed the Logback dependencies.

## [1.0.5], [1.0.6] — 2015-10-31, 2015-11-23

- Added the discretization approximation error computation for the GrammarViz 3.0 work.

## [1.0.4] — 2015-10-29

- Fixed SAX via sliding window: the last window is now included.

## [1.0.3] — 2015-10-12

- Faster PAA.

## [1.0.1], [1.0.2] — 2015-10-06, 2015-10-09

- More tests, bug fixes, CI.

## [0.1.0 – 1.0.0] — 2015-05-06 to 2015-09-23

- The SAX code was cleaned up and split out of the old JMotif code base.
- Tags: 0.1.0 (2015-05-06), 0.3.0 (2015-06-12, not on Maven Central), 0.3.3 (2015-06-16),
  0.4.0 (2015-06-17), 0.5.0 (2015-06-20), 0.6.0 (2015-08-07), 0.7.0 (2015-09-03),
  0.8.0 (2015-09-04), 0.9.0 (2015-09-22), 1.0.0 (2015-09-23).
