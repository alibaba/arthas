# memory

查看 JVM 内存信息。

具体字段信息，参考：

- [MemoryMXBean#getHeapMemoryUsage()](<https://docs.oracle.com/en/java/javase/11/docs/api/java.management/java/lang/management/MemoryMXBean.html#getHeapMemoryUsage()>)
- [MemoryMXBean#getNonHeapMemoryUsage()](<https://docs.oracle.com/en/java/javase/11/docs/api/java.management/java/lang/management/MemoryMXBean.html#getNonHeapMemoryUsage()>)

具体代码：

- https://github.com/alibaba/arthas/blob/master/core/src/main/java/com/taobao/arthas/core/command/monitor200/MemoryCommand.java

## 使用参考

```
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

### 如何理解 `usage`

- 对于 `heap`、`nonheap` 及其内存池，`usage` 通常是 `used` 占 `max` 的百分比。如果 `max` 为 `-1`，表示上限未定义，此时用已提交的内存量（`total`）作为分母。
- 对于 `direct` 和 `mapped`，`max` 显示为 `-`。Arthas 用缓冲池占用的内存除以池中所有缓冲区的总容量（`total`）。示例中 `direct` 的 `100.00%` 不能说明 JVM 已达到直接内存上限。

Arthas 在转换显示单位之前用字节数计算百分比。分母为零时显示 `0.00%`。
