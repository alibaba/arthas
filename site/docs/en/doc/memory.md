# memory

View the JVM memory information.

For field information, refer to:

- [MemoryMXBean#getHeapMemoryUsage()](<https://docs.oracle.com/en/java/javase/11/docs/api/java.management/java/lang/management/MemoryMXBean.html#getHeapMemoryUsage()>)
- [MemoryMXBean#getNonHeapMemoryUsage()](<https://docs.oracle.com/en/java/javase/11/docs/api/java.management/java/lang/management/MemoryMXBean.html#getNonHeapMemoryUsage()>)

Source code:

- https://github.com/alibaba/arthas/blob/master/core/src/main/java/com/taobao/arthas/core/command/monitor200/MemoryCommand.java

## Usage

```bash
$ memory
Memory                           used      total      max        usage
heap                             32M       256M       4096M      0.79%
g1_eden_space                    11M       68M        -1         16.18%
g1_old_gen                       17M       184M       4096M      0.43%
g1_survivor_space                4M        4M         -1         100.00%
nonheap                          35M       39M        -1         89.55%
codeheap_'non-nmethods'          1M        2M         5M         20.53%
metaspace                        26M       27M        -1         96.88%
codeheap_'profiled_nmethods'     4M        4M         117M       3.57%
compressed_class_space           2M        3M         1024M      0.29%
codeheap_'non-profiled_nmethods' 685K      2496K      120032K    0.57%
mapped                           0K        0K         -          0.00%
direct                           48M       48M        -          100.00%
```

### Reading the `usage` column

- For `heap`, `nonheap` and their memory pools, `usage` normally shows `used` as a percentage of `max`. When `max` is undefined (`-1`), Arthas uses the committed memory (`total`) instead.
- For `direct` and `mapped`, `max` is shown as `-`. Arthas divides the memory used by the buffer pool by the combined capacity of its buffers (`total`). The `100.00%` shown for `direct` in the example does not tell you whether the JVM has reached its direct memory limit.

Arthas calculates the percentage from byte counts before formatting the sizes. A zero denominator produces `0.00%`.
