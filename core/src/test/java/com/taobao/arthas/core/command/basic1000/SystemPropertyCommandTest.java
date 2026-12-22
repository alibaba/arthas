package com.taobao.arthas.core.command.basic1000;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import org.junit.Assert;
import org.junit.Test;

import com.taobao.arthas.core.command.model.MessageModel;
import com.taobao.arthas.core.command.model.ResultModel;
import com.taobao.arthas.core.command.model.SystemPropertyModel;
import com.taobao.arthas.core.shell.cli.CliToken;
import com.taobao.arthas.core.shell.cli.CliTokens;
import com.taobao.arthas.core.shell.command.CommandProcess;
import com.taobao.middleware.cli.CLI;
import com.taobao.middleware.cli.CommandLine;
import com.taobao.middleware.cli.annotations.CLIConfigurator;

public class SystemPropertyCommandTest {

    private static final String PROPERTY = SystemPropertyCommandTest.class.getName() + ".property";

    @Test
    public void testEmptyValueReplacesExistingProperty() throws Throwable {
        assertPropertyUpdate("''", "", "initial-value");
    }

    @Test
    public void testSpacesReplaceExistingProperty() throws Throwable {
        assertPropertyUpdate("'   '", "   ", "initial-value");
    }

    @Test
    public void testEmptyValueCreatesMissingProperty() throws Throwable {
        assertPropertyUpdate("''", "", null);
    }

    @Test
    public void testSpacesCreateMissingProperty() throws Throwable {
        assertPropertyUpdate("'   '", "   ", null);
    }

    @Test
    public void testOrdinaryValueUpdatesProperty() throws Throwable {
        assertPropertyUpdate("replacement", "replacement", "initial-value");
    }

    @Test
    public void testQuotedWordsUpdateProperty() throws Throwable {
        assertPropertyUpdate("'two words'", "two words", "initial-value");
    }

    @Test
    public void testOmittedValueReadsExistingProperty() throws Throwable {
        String previous = System.getProperty(PROPERTY);
        try {
            System.setProperty(PROPERTY, "initial-value");
            RecordingProcess process = execute(null, null);
            Assert.assertEquals("initial-value", System.getProperty(PROPERTY));
            Assert.assertEquals(0, process.status);
            Assert.assertEquals(1, process.endCalls);
            Assert.assertEquals(1, process.results.size());
            assertPropertyResult(process.results.get(0), "initial-value");
        } finally {
            restoreProperty(previous);
        }
    }

    @Test
    public void testOmittedValueReportsMissingProperty() throws Throwable {
        String previous = System.getProperty(PROPERTY);
        try {
            System.clearProperty(PROPERTY);
            RecordingProcess process = execute(null, null);
            Assert.assertNull(System.getProperty(PROPERTY));
            Assert.assertEquals(1, process.status);
            Assert.assertEquals(1, process.endCalls);
            Assert.assertEquals("There is no property with the key " + PROPERTY, process.message);
            Assert.assertTrue(process.results.isEmpty());
        } finally {
            restoreProperty(previous);
        }
    }

    private void assertPropertyUpdate(String rawValue, String value, String initialValue) throws Throwable {
        String previous = System.getProperty(PROPERTY);
        try {
            if (initialValue == null) {
                System.clearProperty(PROPERTY);
            } else {
                System.setProperty(PROPERTY, initialValue);
            }
            RecordingProcess process = execute(rawValue, value);
            Assert.assertEquals(value, System.getProperty(PROPERTY));
            Assert.assertEquals(0, process.status);
            Assert.assertEquals(1, process.endCalls);
            Assert.assertEquals(2, process.results.size());
            Assert.assertTrue(process.results.get(0) instanceof MessageModel);
            assertPropertyResult(process.results.get(1), value);
        } finally {
            restoreProperty(previous);
        }
    }

    private RecordingProcess execute(String rawValue, String value) throws Throwable {
        List<String> args = new ArrayList<String>();
        boolean commandRemoved = false;
        String line = "sysprop " + PROPERTY + (rawValue == null ? "" : " " + rawValue);
        for (CliToken token : CliTokens.tokenize(line)) {
            if (token.isText()) {
                if (!commandRemoved) {
                    Assert.assertEquals("sysprop", token.value());
                    commandRemoved = true;
                } else {
                    args.add(token.value());
                }
            }
        }
        Assert.assertEquals(value == null ? 1 : 2, args.size());
        CLI cli = CLIConfigurator.define(SystemPropertyCommand.class, true);
        CommandLine commandLine = cli.parse(args, true);
        Assert.assertEquals(PROPERTY, commandLine.getArgumentValue("property-name"));
        Assert.assertEquals(value, commandLine.getArgumentValue("property-value"));
        SystemPropertyCommand command = new SystemPropertyCommand();
        CLIConfigurator.inject(commandLine, command);
        RecordingProcess process = new RecordingProcess();
        command.process(process.proxy());
        return process;
    }

    private void assertPropertyResult(ResultModel result, String value) {
        Assert.assertTrue(result instanceof SystemPropertyModel);
        SystemPropertyModel property = (SystemPropertyModel) result;
        Assert.assertEquals(1, property.getProps().size());
        Assert.assertEquals(value, property.getProps().get(PROPERTY));
    }

    private void restoreProperty(String previous) {
        if (previous == null) {
            System.clearProperty(PROPERTY);
        } else {
            System.setProperty(PROPERTY, previous);
        }
    }

    private static class RecordingProcess implements InvocationHandler {
        private final List<ResultModel> results = new ArrayList<ResultModel>();
        private int status = Integer.MIN_VALUE;
        private int endCalls;
        private String message;

        private CommandProcess proxy() {
            return (CommandProcess) Proxy.newProxyInstance(CommandProcess.class.getClassLoader(),
                    new Class<?>[] { CommandProcess.class }, this);
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] arguments) {
            if ("appendResult".equals(method.getName())) {
                results.add((ResultModel) arguments[0]);
            } else if ("end".equals(method.getName())) {
                endCalls++;
                status = arguments == null || arguments.length == 0 ? 0 : (Integer) arguments[0];
                message = arguments != null && arguments.length == 2 ? (String) arguments[1] : null;
            } else if ("toString".equals(method.getName())) {
                return "sysprop-test-process";
            } else if ("hashCode".equals(method.getName())) {
                return System.identityHashCode(proxy);
            } else if ("equals".equals(method.getName())) {
                return proxy == arguments[0];
            }
            return null;
        }
    }
}
