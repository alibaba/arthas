package com.taobao.arthas.core.shell.command.internal;

import com.taobao.arthas.core.shell.cli.CliToken;
import com.taobao.arthas.core.shell.cli.CliTokens;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Assert;
import org.junit.Test;

public class StdoutHandlerTest {

    @Test
    public void testRepeatedCommandNamePattern() {
        List<CliToken> tokens = CliTokens.tokenize("grep grep");

        Assert.assertEquals(Collections.singletonList("grep"), StdoutHandler.parseArgs(tokens, "grep"));
        StdoutHandler handler = StdoutHandler.inject(tokens);
        Assert.assertEquals("grep\ncontains grep\n", handler.apply("grep\nother\ncontains grep\n"));
    }

    @Test
    public void testRepeatedCommandNameQuotedPattern() {
        List<CliToken> tokens = CliTokens.tokenize("grep 'grep'");

        Assert.assertEquals(Collections.singletonList("grep"), StdoutHandler.parseArgs(tokens, "grep"));
        StdoutHandler handler = StdoutHandler.inject(tokens);
        Assert.assertEquals("contains grep\n", handler.apply("other\ncontains grep\n"));
    }

    @Test
    public void testRepeatedCommandNameAfterOptions() {
        List<CliToken> tokens = CliTokens.tokenize("grep -c -i grep");

        Assert.assertEquals(Arrays.asList("-c", "-i", "grep"), StdoutHandler.parseArgs(tokens, "grep"));
        StdoutHandler handler = StdoutHandler.inject(tokens);
        Assert.assertTrue(handler instanceof StatisticsFunction);
        Assert.assertNull(handler.apply("GREP\nother\ngrep\n"));
        Assert.assertEquals("2\n", ((StatisticsFunction) handler).result());
    }

    @Test
    public void testRepeatedCommandNameTeeArgument() {
        List<CliToken> tokens = CliTokens.tokenize("tee -a tee");

        Assert.assertEquals(Arrays.asList("-a", "tee"), StdoutHandler.parseArgs(tokens, "tee"));
    }

    @Test
    public void testOtherArgumentsKeepTheirOrder() {
        List<CliToken> tokens = CliTokens.tokenize("grep -n needle");

        Assert.assertEquals(Arrays.asList("-n", "needle"), StdoutHandler.parseArgs(tokens, "grep"));
        StdoutHandler handler = StdoutHandler.inject(tokens);
        Assert.assertEquals("1:needle\n3:needle text\n", handler.apply("needle\nother\nneedle text\n"));
    }
}
