package com.taobao.arthas.core.command.basic1000;

import java.io.File;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.taobao.arthas.core.shell.command.CommandProcess;
import com.taobao.arthas.core.shell.session.Session;

public class CatCommandSizeLimitTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void testRejectsANonPositiveSizeLimit() throws Exception {
        File input = folder.newFile("input.txt");
        Files.write(input.toPath(), "hello".getBytes(StandardCharsets.UTF_8));

        for (int limit : new int[] { 0, -1 }) {
            CatCommand command = new CatCommand();
            command.setFiles(java.util.Collections.singletonList(input.getAbsolutePath()));
            command.setSizeLimit(limit);

            Recorder recorder = new Recorder();
            command.process(process(recorder));

            Assert.assertEquals("sizeLimit " + limit, -1, recorder.endCode);
            Assert.assertEquals("sizeLimit " + limit, 1, recorder.messages.size());
            Assert.assertTrue(recorder.messages.get(0),
                    recorder.messages.get(0).contains("sizeLimit must be greater than 0"));
        }
    }

    @Test
    public void testKeepsTheDefaultLimit() throws Exception {
        File input = folder.newFile("small.txt");
        Files.write(input.toPath(), "hello".getBytes(StandardCharsets.UTF_8));

        CatCommand command = new CatCommand();
        command.setFiles(java.util.Collections.singletonList(input.getAbsolutePath()));

        Recorder recorder = new Recorder();
        command.process(process(recorder));

        Assert.assertEquals(0, recorder.endCode);
        Assert.assertTrue(recorder.messages.isEmpty());
    }

    private CommandProcess process(Recorder recorder) {
        Session session = (Session) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] { Session.class },
                (proxy, method, args) -> method.getReturnType() == boolean.class ? Boolean.TRUE : null);

        return (CommandProcess) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] { CommandProcess.class }, new InvocationHandler() {
                    @Override
                    public Object invoke(Object proxy, Method method, Object[] args) {
                        if ("session".equals(method.getName())) {
                            return session;
                        }
                        if ("end".equals(method.getName())) {
                            if (args != null && args.length > 0 && args[0] instanceof Integer) {
                                recorder.endCode = (Integer) args[0];
                            }
                            if (args != null && args.length > 1 && args[1] != null) {
                                recorder.messages.add(String.valueOf(args[1]));
                            }
                            return null;
                        }
                        if (method.getReturnType() == boolean.class) {
                            return Boolean.TRUE;
                        }
                        if (method.getReturnType() == CommandProcess.class) {
                            return proxy;
                        }
                        return null;
                    }
                });
    }

    private static class Recorder {
        int endCode;
        final List<String> messages = new ArrayList<String>();
    }
}
