# Moving Average Algorithm Performance Analysis

## Objective

This experiment evaluates the computational efficiency and numerical accuracy of two moving average algorithms implemented in WeightTracker:

- Conventional nested-loop moving average
- Optimized sliding window moving average

The objective is to determine whether empirical performance measurements support the theoretical complexity analysis and justify the selection of the sliding window algorithm.

## Theoretical Complexity

The conventional algorithm independently calculates the sum of each complete window, requiring k(n − k + 1) summation operations and an upper-bound time complexity of O(nk).

The sliding window algorithm maintains a running sum by subtracting the outgoing measurement and adding the incoming measurement. It requires 2n − k summation and subtraction operations and has a time complexity of O(n).

Both algorithms require O(1) auxiliary space, excluding their output arrays. When the window size is constant, both algorithms exhibit O(n) time complexity.

Primitive double arrays were selected to provide constant-time indexed access and avoid object boxing overhead.

## Experimental Environment

| Component | Specification |
|---|---|
| Processor | Intel Core i5-6500 @ 3.20 GHz |
| Physical cores | 4 |
| Logical processors | 4 |
| Memory | 15.91 GB |
| Operating system | Windows 10 |
| Architecture | AMD64 |
| Java version | 25.0.4 |
| JVM | OpenJDK 64-Bit Server VM |

## Methodology

Synthetic weight measurements ranging from 150 to 250 pounds were generated using a fixed random seed of 42.

Each experimental configuration included five warm-up trials and ten measured trials per algorithm. Execution order alternated between algorithms to reduce systematic ordering bias.

Execution times were measured using System.nanoTime(). Three independent JVM executions were performed, producing 600 measured algorithm executions across ten experimental configurations per run.

Representative execution times were calculated using the median of the three reported median execution times for each algorithm.

Measured speedup was calculated by dividing the representative conventional execution time by the representative sliding window execution time.

## Experiment A: Dataset Size Scalability

The window size remained constant at 30 measurements.

| Dataset Size | Conventional (ms) | Sliding Window (ms) | Speedup |
|---:|---:|---:|---:|
| 1,000 | 0.112400 | 0.066100 | 1.70x |
| 10,000 | 0.273200 | 0.253700 | 1.08x |
| 50,000 | 1.267300 | 0.404400 | 3.13x |
| 100,000 | 1.940450 | 0.380150 | 5.10x |
| 500,000 | 11.736950 | 4.083900 | 2.87x |

The results broadly support the expected linear scalability of both algorithms when the window size remains constant. The sliding window algorithm achieved lower representative execution times across all tested dataset sizes.

However, the optimized algorithm was slower in one individual comparison involving 10,000 measurements. This demonstrates that theoretical efficiency does not guarantee superior execution time in every experimental observation.

## Experiment B: Window Size Scalability

The dataset size remained constant at 100,000 measurements.

| Window Size | Conventional (ms) | Sliding Window (ms) | Speedup |
|---:|---:|---:|---:|
| 7 | 0.700400 | 0.369450 | 1.90x |
| 30 | 2.508450 | 0.800350 | 3.13x |
| 100 | 9.780900 | 0.969200 | 10.09x |
| 365 | 47.662850 | 0.832800 | 57.23x |
| 1,000 | 129.808100 | 0.362700 | 357.89x |

The conventional algorithm exhibited substantial execution time growth as the window size increased. The sliding window algorithm remained below one millisecond across all representative configurations.

At a window size of 1,000, the sliding window algorithm achieved a representative speedup of approximately 357.89 times, corresponding to a 99.72% reduction in execution time.

All three independent benchmark runs demonstrated speedups exceeding 340 times for this configuration.

These results support the selection of the sliding window algorithm because its computational complexity does not increase proportionally with window size.

## Numerical Accuracy

The largest observed absolute difference between corresponding algorithm outputs was approximately 4.89 × 10^-12 pounds.

All recorded numerical differences were below the intended benchmark tolerance of 1 × 10^-8 pounds.

The original benchmark logs reported a configured tolerance of 1.0. Although this configuration was less restrictive than intended, the recorded maximum absolute differences independently demonstrate that the tested outputs satisfied the stricter intended tolerance.

The benchmark tolerance requires correction and a subsequent validation execution.

## Design Trade-offs

The sliding window algorithm reduces redundant arithmetic operations by retaining computational state between consecutive windows.

However, maintaining a running sum introduces the possibility of accumulated floating-point rounding error. Automated equivalence testing and numerical comparisons were used to evaluate this limitation across representative datasets.

Both implementations allocate complete output arrays. Although the dashboard currently requires only the latest two moving averages, retaining the complete output supports historical analysis and potential future visualization features.

## Limitations

The benchmark measures algorithm execution on a desktop JVM rather than end-to-end Android application performance.

Results may be influenced by JVM compilation, garbage collection, operating system scheduling, memory allocation, hardware characteristics, and limited warm-up iterations.

The original benchmark logs contain median execution times rather than individual trial measurements, limiting statistical analysis of within-run variation.

Synthetic datasets do not necessarily represent the size or distribution of typical user weight histories. In particular, the largest tested configurations demonstrate scalability rather than expected everyday application workloads.

The experiment is a lightweight comparative benchmark rather than a formal Java Microbenchmark Harness study.

## Conclusion

The experimental results support the theoretical complexity analysis and justify the use of the sliding window algorithm for WeightTracker's historical weight analysis.

The optimized algorithm demonstrated lower representative execution times across all tested configurations while maintaining numerical agreement within the intended tolerance.

The most substantial performance improvements occurred as window size increased, demonstrating the practical benefit of eliminating redundant computations.

## Supporting Evidence

- benchmark-run-1.txt
- benchmark-run-2.txt
- benchmark-run-3.txt
- hardware.txt

Benchmark source: `app/src/test/java/com/example/weighttracker/WeightTrendBenchmark.java`

AI assistance was used to support benchmark design, implementation, and interpretation. Experimental measurements were collected by executing the benchmark locally.