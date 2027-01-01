package com.taobao.arthas.core.command.monitor200;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.taobao.arthas.core.command.express.ExpressException;
import com.taobao.arthas.core.command.model.MonitorModel;
import com.taobao.arthas.core.command.model.ResultModel;
import com.taobao.arthas.core.shell.command.CommandProcess;
import com.taobao.arthas.core.shell.session.Session;

class MonitorAdviceListenerTest {

    private static final String DESC = "(Ljava/lang/Object;)V";

    private CommandProcess process;
    private MonitorAdviceListener listener;

    @BeforeEach
    void setUp() {
        process = mock(CommandProcess.class);
        when(process.session()).thenReturn(mock(Session.class));
        when(process.times()).thenReturn(new AtomicInteger());
    }

    @AfterEach
    void tearDown() {
        listener.destroy();
    }

    @Test
    void countsOnlyTheOuterCallWhenItAloneMeetsTheCondition() throws Throwable {
        listener = listener("params[0] == 3");

        recurse(3);

        assertThat(report().getTotal()).isEqualTo(1);
    }

    @Test
    void countsOnlyTheInnerCallWhenItAloneMeetsTheCondition() throws Throwable {
        listener = listener("params[0] == 1");

        recurse(3);

        assertThat(report().getTotal()).isEqualTo(1);
    }

    @Test
    void keepsTheCostOfTheOuterCallWhenTheInnerCallIsFilteredOut() throws Throwable {
        listener = listener("params[0] == 2");

        before(2);
        before(1);
        Thread.sleep(50);
        after(1);
        after(2);

        MonitorData data = report();
        assertThat(data.getTotal()).isEqualTo(1);
        assertThat(data.getCost()).isBetween(50.0, 30000.0);
    }

    @Test
    void leavesOutACallWhoseConditionFails() throws Throwable {
        listener = listener("params[0].length() > 1");

        assertThatThrownBy(() -> before(new Object[] { null })).isInstanceOf(ExpressException.class);
        after(new Object[] { null });
        before("long");
        after("long");

        assertThat(report().getTotal()).isEqualTo(1);
    }

    @Test
    void countsEveryCallWithoutACondition() throws Throwable {
        listener = listener(null);

        recurse(3);

        assertThat(report().getTotal()).isEqualTo(3);
    }

    private MonitorAdviceListener listener(String condition) {
        MonitorCommand command = new MonitorCommand();
        command.setConditionExpress(condition);
        command.setBefore(true);
        command.setCycle(60);
        command.setNumberOfLimit(100);
        return new MonitorAdviceListener(command, process, false);
    }

    private void recurse(int n) throws Throwable {
        before(n);
        if (n > 1) {
            recurse(n - 1);
        }
        after(n);
    }

    private void before(Object... args) throws Throwable {
        listener.before(MonitorAdviceListenerTest.class, "recurse", DESC, this, args);
    }

    private void after(Object... args) throws Throwable {
        listener.afterReturning(MonitorAdviceListenerTest.class, "recurse", DESC, this, args, null);
    }

    /** 定时器启动后会立即输出一次已有的统计数据 */
    private MonitorData report() {
        verify(process, never()).appendResult(any(ResultModel.class));
        listener.create();
        ArgumentCaptor<ResultModel> captor = ArgumentCaptor.forClass(ResultModel.class);
        verify(process, timeout(10000)).appendResult(captor.capture());
        assertThat(((MonitorModel) captor.getValue()).getMonitorDataList()).hasSize(1);
        return ((MonitorModel) captor.getValue()).getMonitorDataList().get(0);
    }
}
