package com.taobao.arthas.core.command.basic1000;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import org.junit.Assert;
import org.junit.Test;

import com.taobao.arthas.core.command.model.ResultModel;
import com.taobao.arthas.core.shell.command.CommandProcess;
import com.taobao.arthas.core.shell.session.Session;

public class JFRCommandErrorPathTest {

    @Test
    public void testDumpWithoutRecordingsEndsCleanly() {
        JFRCommand command = new JFRCommand();
        command.setCmd("dump");

        Recorder recorder = new Recorder();
        command.process(process(recorder));

        Assert.assertEquals(Integer.valueOf(-1), recorder.endCode);
        Assert.assertEquals(1, recorder.messages.size());
        Assert.assertTrue(recorder.messages.get(0).contains("No recordings to dump"));
    }

    @Test
    public void testStartWithAnInvalidMaxSizeEndsCleanly() {
        JFRCommand command = new JFRCommand();
        command.setCmd("start");
        command.setMaxSize("not-a-size");

        Recorder recorder = new Recorder();
        command.process(process(recorder));

        Assert.assertEquals(Integer.valueOf(-1), recorder.endCode);
        Assert.assertEquals(1, recorder.messages.size());
    }

    @Test
    public void testAnUnknownSubcommandEndsCleanly() {
        JFRCommand command = new JFRCommand();
        command.setCmd("nope");

        Recorder recorder = new Recorder();
        command.process(process(recorder));

        Assert.assertEquals(Integer.valueOf(-1), recorder.endCode);
        Assert.assertEquals(1, recorder.messages.size());
        Assert.assertTrue(recorder.messages.get(0).contains("Please input correct jfr command"));
    }

    static class Recorder {
        Integer endCode;
        final List<String> messages = new ArrayList<>();
        boolean ended;
    }

    private CommandProcess process(Recorder recorder) {
        Session session = (Session) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] { Session.class },
                (proxy, method, args) -> method.getReturnType() == boolean.class ? Boolean.TRUE : null);

        return (CommandProcess) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] { CommandProcess.class }, new InvocationHandler() {
                    @Override
                    public Object invoke(Object proxy, Method method, Object[] args) {
                        switch (method.getName()) {
                            case "session":
                                return session;
                            case "end":
                                if (args != null && args.length > 0 && args[0] instanceof Integer) {
                                    recorder.endCode = (Integer) args[0];
                                }
                                if (args != null && args.length > 1 && args[1] != null) {
                                    recorder.messages.add(String.valueOf(args[1]));
                                }
                                recorder.ended = true;
                                return null;
                            case "appendResult":
                                if (recorder.ended) {
                                    throw new IllegalStateException(
                                            "Cannot write to standard output when terminated");
                                }
                                return null;
                            default:
                                Class<?> type = method.getReturnType();
                                if (type == boolean.class) {
                                    return Boolean.FALSE;
                                }
                                if (type == int.class) {
                                    return 0;
                                }
                                return null;
                        }
                    }
                });
    }
}
