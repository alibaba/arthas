package com.taobao.arthas.core.command.view;

import java.util.Locale;

import org.junit.Assert;
import org.junit.Test;

import com.taobao.text.ui.TableElement;
import com.taobao.text.util.RenderUtil;

public class MemoryViewLocaleTest {

    @Test
    public void testUsageKeepsADotPercentageInACommaLocale() {
        Locale original = Locale.getDefault();
        Locale.setDefault(Locale.GERMANY);
        try {
            MemoryView.MemoryEntry entry = new MemoryView.MemoryEntry("heap", 1024L * 1024, 8L * 1024 * 1024, 8L * 1024 * 1024);
            TableElement table = new TableElement();
            entry.addTableRow(table);

            String output = RenderUtil.render(table, 200);

            Assert.assertTrue(output, output.contains("12.50%"));
            Assert.assertFalse(output, output.contains("12,50%"));
        } finally {
            Locale.setDefault(original);
        }
    }
}
