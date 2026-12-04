package com.taobao.arthas.core.command.view;

import org.junit.Assert;
import org.junit.Test;
import org.mockito.Mockito;

import com.taobao.arthas.core.command.model.MethodNode;
import com.taobao.arthas.core.command.model.ThreadNode;
import com.taobao.arthas.core.command.model.TraceModel;
import com.taobao.arthas.core.shell.command.CommandProcess;

public class TraceViewZeroParentCostTest {

    @Test
    public void testAParentWithNoCostPrintsAPercentageInsteadOfNaN() {
        ThreadNode thread = new ThreadNode();
        MethodNode parent = new MethodNode("Demo", "run", 1, false);
        MethodNode child = new MethodNode("Demo", "work", 2, false);
        child.setTimes(1);
        parent.addChild(child);
        thread.addChild(parent);

        CommandProcess process = Mockito.mock(CommandProcess.class);
        StringBuilder output = new StringBuilder();
        Mockito.when(process.width()).thenReturn(200);
        Mockito.when(process.write(Mockito.anyString())).thenAnswer(invocation -> {
            output.append(invocation.getArgument(0, String.class));
            return process;
        });

        new TraceView().draw(process, new TraceModel(thread, 2));

        String rendered = output.toString();
        Assert.assertFalse(rendered, rendered.contains("NaN"));
        Assert.assertTrue(rendered, rendered.contains("0.00%"));
    }
}
