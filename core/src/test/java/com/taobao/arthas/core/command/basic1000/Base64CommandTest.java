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

import com.taobao.arthas.core.command.model.Base64Model;
import com.taobao.arthas.core.shell.command.CommandProcess;
import com.taobao.arthas.core.shell.session.Session;

public class Base64CommandTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void testClosesTheEncodedFileItWrites() throws Exception {
        File input = folder.newFile("input.txt");
        Files.write(input.toPath(), "hello".getBytes(StandardCharsets.UTF_8));
        File output = new File(folder.getRoot(), "output.txt");

        run(command(input, output));

        Assert.assertEquals("aGVsbG8=", new String(Files.readAllBytes(output.toPath()), StandardCharsets.UTF_8));
        // On Windows a handle the command forgot to close keeps the file from being deleted (no FILE_SHARE_DELETE).
        Files.delete(output.toPath());
    }

    private Base64Command command(File input, File output) {
        Base64Command command = new Base64Command();
        command.setFiles(input.getAbsolutePath());
        command.setOutput(output.getAbsolutePath());
        return command;
    }

    private void run(Base64Command command) {
        Recorder recorder = new Recorder();
        command.process(process(recorder));
        Assert.assertEquals(recorder.messages.toString(), 0, recorder.endCode);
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
                            return null;
                        case "appendResult":
                            if (args[0] instanceof Base64Model) {
                                recorder.messages.add(String.valueOf(((Base64Model) args[0]).getContent()));
                            }
                            return null;
                        default:
                            break;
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
