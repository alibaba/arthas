package com.taobao.arthas.core.util.affect;

import java.util.concurrent.TimeUnit;

import static java.lang.System.nanoTime;

/**
 * 影响反馈
 * Created by vlinux on 15/5/21.
 * @author diecui1202 on 2017/10/26
 */
public class Affect {

    private final long start = nanoTime();

    /**
     * 影响耗时(ms)
     *
     * @return 获取耗时(ms)
     */
    public long cost() {
        return TimeUnit.NANOSECONDS.toMillis(nanoTime() - start);
    }

    @Override
    public String toString() {
        return String.format("Affect cost in %s ms.", cost());
    }
}
