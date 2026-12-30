package com.taobao.arthas.core.shell.cli.impl;

import com.taobao.arthas.core.shell.cli.CliToken;
import com.taobao.arthas.core.shell.cli.CliTokens;
import org.junit.Assert;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

public class CliTokenImplTest {

    /**
     * supported:
     * <p>
     * case1:
     * thread| grep xxx
     * [thread|, grep, xxx] -> [thread, |, grep, xxx]
     * case:2
     * thread | grep xxx
     * [thread, |, grep, xxx] -> [thread, |, grep, xxx]
     * case3:
     * thread |grep xxx
     * [thread, |grep] -> [thread, |, grep, xxx]
     */
    @Test
    public void testSupportedPipeCharWithoutRegex() {
        String[] expectedTextTokenValue = new String[]{"thread", "|", "grep", "xxx"};
        List<CliToken> actualTokens = CliTokenImpl.tokenize("thread| grep xxx");
        assertEquals(expectedTextTokenValue, actualTokens);

        actualTokens = CliTokenImpl.tokenize("thread | grep xxx");
        assertEquals(expectedTextTokenValue, actualTokens);

        actualTokens = CliTokenImpl.tokenize("thread |grep xxx");
        assertEquals(expectedTextTokenValue, actualTokens);
    }

    /**
     * supported:
     * <p>
     * case1:
     * trace -E classA|classB methodA|methodB| grep classA
     * [trace, -E, classA|classB, methodA|methodB|, grep, classA] -> [trace, -E, classA|classB, methodA|methodB, |, grep, classA]
     * case2:
     * trace -E classA|classB methodA|methodB | grep classA
     * [trace, -E, classA|classB, methodA|methodB, |, grep, classA] -> [trace, -E, classA|classB, methodA|methodB, |, grep, classA]
     * case3:
     * trace -E classA|classB methodA|methodB |grep classA
     * [trace, -E, classA|classB, methodA|methodB, |grep, classA] -> [trace, -E, classA|classB, methodA|methodB, |, grep, classA]
     */
    @Test
    public void testSupportedPipeCharWithRegex() {
        String[] expectedTextTokenValue = new String[]{"trace", "-E", "classA|classB", "methodA|methodB", "|", "grep", "classA"};
        List<CliToken> actualTokens = CliTokenImpl.tokenize("trace -E classA|classB methodA|methodB| grep classA");
        assertEquals(expectedTextTokenValue, actualTokens);

        actualTokens = CliTokenImpl.tokenize("trace -E classA|classB methodA|methodB | grep classA");
        assertEquals(expectedTextTokenValue, actualTokens);

        actualTokens = CliTokenImpl.tokenize("trace -E classA|classB methodA|methodB |grep classA");
        assertEquals(expectedTextTokenValue, actualTokens);
    }

    /**
     * unsupported:
     * <p>
     * case1:
     * thread|grep xxx
     * [thread|grep, xxx] -> [thread|grep, xxx]
     * case2:
     * trace -E classA|classB methodA|methodB|grep classA
     * [trace, -E, classA|classB, methodA|methodB|grep, classA] -> [trace, -E, classA|classB, methodA|methodB|grep, classA]
     * case3:
     * trace -E classA|classB| methodA|methodB | grep classA
     * [trace, -E, classA|classB|, methodA|methodB, |, grep, classA] -> [trace, -E, classA|classB，|, methodA|methodB, |, grep, classA]
     */
    @Test
    public void testUnSupportedPipeChar() {
        String[] expectedTextTokenValue = new String[]{"thread|grep", "xxx"};
        List<CliToken> actualTokens = CliTokenImpl.tokenize("thread|grep xxx");
        assertEquals(expectedTextTokenValue, actualTokens);

        expectedTextTokenValue = new String[]{"trace", "-E", "classA|classB", "methodA|methodB|grep", "classA"};
        actualTokens = CliTokenImpl.tokenize("trace -E classA|classB methodA|methodB|grep classA");
        assertEquals(expectedTextTokenValue, actualTokens);

        expectedTextTokenValue = new String[]{"trace", "-E", "classA|classB", "|", "methodA|methodB", "|", "grep", "classA"};
        actualTokens = CliTokenImpl.tokenize("trace -E classA|classB| methodA|methodB | grep classA");
        assertEquals(expectedTextTokenValue, actualTokens);
    }

    @Test
    public void testQuotedLeadingPipeRemainsLiteral() {
        assertTokenization("sysprop | grep '|head'", "sysprop", "|", "grep", "|head");
        assertTokenization("sysprop | grep \"|head\"", "sysprop", "|", "grep", "|head");
    }

    @Test
    public void testQuotedTrailingPipeRemainsLiteral() {
        assertTokenization("sysprop | grep 'tail|'", "sysprop", "|", "grep", "tail|");
        assertTokenization("sysprop | grep \"tail|\"", "sysprop", "|", "grep", "tail|");
    }

    @Test
    public void testEscapedLeadingPipeRemainsLiteral() {
        assertTokenization("sysprop | grep \\|head", "sysprop", "|", "grep", "|head");
    }

    @Test
    public void testEscapedTrailingPipeRemainsLiteral() {
        assertTokenization("sysprop | grep tail\\|", "sysprop", "|", "grep", "tail|");
    }

    @Test
    public void testQuotedPartsPreserveLiteralPipe() {
        assertTokenization("sysprop | grep prefix'|'", "sysprop", "|", "grep", "prefix|");
        assertTokenization("sysprop | grep '|'suffix", "sysprop", "|", "grep", "|suffix");
    }

    @Test
    public void testQuotesInsidePipeDelimitedCommands() {
        assertTokenization("'sysprop'| grep java", "sysprop", "|", "grep", "java");
        assertTokenization("sysprop |'grep' java", "sysprop", "|", "grep", "java");
    }

    @Test
    public void testEscapedBackslashBeforePipeSeparatesCommands() {
        assertTokenization("sysprop\\\\| grep java", "sysprop\\", "|", "grep", "java");
    }

    @Test
    public void testQuotedLiteralPipeInChainedPipeline() {
        assertTokenization("sysprop | grep '|label|' | wc", "sysprop", "|", "grep", "|label|", "|", "wc");
    }

    private void assertTokenization(String command, String... expectedValues) {
        List<String> textValues = new ArrayList<String>();
        StringBuilder reconstructed = new StringBuilder();
        for (CliToken token : CliTokens.tokenize(command)) {
            reconstructed.append(token.raw());
            if (token.isText()) {
                textValues.add(token.value());
            }
        }
        Assert.assertEquals(Arrays.asList(expectedValues), textValues);
        Assert.assertEquals(command, reconstructed.toString());
    }

    private void assertEquals(String[] expectedTextTokenValue, List<CliToken> actualTokens) {
        removeBlankToken(actualTokens);
        for (int i = 0; i < expectedTextTokenValue.length; i++) {
            Assert.assertEquals(expectedTextTokenValue[i], actualTokens.get(i).value());
        }
    }

    private void removeBlankToken(List<CliToken> cliTokens) {
        CliToken blankToken = new CliTokenImpl(false, " ");
        Iterator<CliToken> it = cliTokens.iterator();
        while (it.hasNext()) {
            CliToken token = it.next();
            if (blankToken.equals(token)) {
                it.remove();
            }
        }
    }

}
