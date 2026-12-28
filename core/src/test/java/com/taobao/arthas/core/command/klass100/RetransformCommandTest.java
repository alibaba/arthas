package com.taobao.arthas.core.command.klass100;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.security.ProtectionDomain;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Assert;
import org.junit.Test;

import com.taobao.arthas.core.shell.command.CommandProcess;
import com.taobao.arthas.core.shell.session.Session;

public class RetransformCommandTest {

    @Test
    public void testClassPatternOverTheLimitDoesNotRetransformOrReportAnInternalError() throws Exception {
        Field transformerField = RetransformCommand.class.getDeclaredField("transformer");
        transformerField.setAccessible(true);
        Object previous = transformerField.get(null);
        transformerField.set(null, new ClassFileTransformer() {
            @Override
            public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                                    ProtectionDomain protectionDomain, byte[] classfileBuffer) {
                return null;
            }
        });

        AtomicInteger retransformCalls = new AtomicInteger();
        Instrumentation instrumentation = (Instrumentation) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] { Instrumentation.class },
                (proxy, method, args) -> {
                    if ("getAllLoadedClasses".equals(method.getName())) {
                        return new Class<?>[] { String.class, Integer.class, Long.class };
                    }
                    if ("retransformClasses".equals(method.getName())) {
                        retransformCalls.incrementAndGet();
                        return null;
                    }
                    return defaultValue(method);
                });

        Recorder recorder = new Recorder();
        try {
            RetransformCommand command = new RetransformCommand();
            command.setClassPattern("java.lang.*");
            command.setLimit(1);

            command.process(process(recorder, instrumentation));

            Assert.assertEquals(Integer.valueOf(-1), recorder.endCode);
            Assert.assertEquals(1, recorder.messages.size());
            Assert.assertTrue(recorder.messages.get(0), recorder.messages.get(0).contains("match classes size"));
            Assert.assertEquals("classes over the limit must not be retransformed", 0, retransformCalls.get());
        } finally {
            transformerField.set(null, previous);
        }
    }

    private static Object defaultValue(Method method) {
        Class<?> type = method.getReturnType();
        if (type == boolean.class) {
            return Boolean.FALSE;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        return null;
    }

    static class Recorder {
        Integer endCode;
        final List<String> messages = new ArrayList<>();
        boolean ended;
    }

    private CommandProcess process(Recorder recorder, Instrumentation instrumentation) {
        Session session = (Session) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] { Session.class }, (proxy, method, args) -> {
                    if ("getInstrumentation".equals(method.getName())) {
                        return instrumentation;
                    }
                    return defaultValue(method);
                });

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
                                return defaultValue(method);
                        }
                    }
                });
    }
}
