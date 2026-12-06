# Database Indexing and Performance Analysis

## Objective

The objective of this enhancement is to improve the efficiency and scalability of user-specific database queries through composite SQLite indexes while preserving query correctness.

## Implementation

Two composite indexes were introduced:

- `idx_weights_user_date`: indexes `user_id`, `date DESC`, and `id DESC`.
- `idx_notifications_user_created`: indexes `user_id`, `created_at DESC`, and `notification_id DESC`.

These indexes correspond to the filtering and ordering requirements of the application's weight and notification retrieval operations.

## Experimental Methodology

The `DatabaseIndexBenchmarkTest` instrumentation class evaluates indexed and unindexed query performance using an isolated SQLite database constructed from the production database schema.

The experiment uses:

- 100 synthetic user accounts.
- Dataset sizes of 1,000, 10,000, and 100,000 records per table.
- Five warm-up executions per query variant.
- Ten measured executions per query variant.
- Alternating execution order.
- Complete result cursor consumption.
- Median execution times measured using `System.nanoTime()`.
- Record-by-record result equivalence verification.

Unindexed execution is simulated using SQLite's `NOT INDEXED` clause, allowing both query variants to operate on identical datasets without modifying the database schema.

## Benchmark Results

| Records | Query | Indexed (ms) | Unindexed (ms) | Speedup | Time Reduction |
|---:|---|---:|---:|---:|---:|
| 1,000 | Weights | 0.291700 | 0.344250 | 1.18x | 15.27% |
| 1,000 | Notifications | 2.179500 | 0.612750 | 0.28x | -255.69% |
| 10,000 | Weights | 0.483950 | 1.588350 | 3.28x | 69.53% |
| 10,000 | Notifications | 0.681350 | 1.259850 | 1.85x | 45.92% |
| 100,000 | Weights | 4.511300 | 10.738700 | 2.38x | 57.99% |
| 100,000 | Notifications | 6.930800 | 12.051900 | 1.74x | 42.49% |

All six result equivalence comparisons passed.

The complete benchmark output is available in `index-benchmark-results.txt`.

## Query Execution Plan Analysis

SQLite's `EXPLAIN QUERY PLAN` command confirmed that both composite indexes were selected for their corresponding indexed queries across all dataset sizes.

Unindexed queries required full table scans and temporary B-tree sorting operations. Indexed queries eliminated these operations by using the composite indexes to locate and retrieve user-specific records in the required order.

## Discussion

Indexed retrieval improved performance in five of the six experimental comparisons.

At 100,000 records per table, indexing reduced weight retrieval time by 57.99% and notification retrieval time by 42.49%. The largest observed speedup was 3.28x for weight retrieval at 10,000 records.

Indexed notification retrieval performed worse at 1,000 records. Potential contributing factors include runtime variability, caching behavior, and the relatively low cost of scanning small tables. The precise cause was not established.

These results demonstrate that indexing can improve retrieval efficiency without changing returned data, while also illustrating that performance improvements are workload-dependent.

## Limitations

- Measurements were collected on an Android emulator rather than a physical device.
- The experiment used synthetic, uniformly distributed records.
- Results represent a single benchmark session.
- Index storage overhead and write-operation costs were not measured.
- Performance improvements are not guaranteed for every workload.

## Conclusion

The composite indexes successfully optimized the query execution strategies used for weight and notification retrieval. All correctness comparisons passed, and the measured performance improvements at larger dataset sizes support the use of indexing to improve database scalability.