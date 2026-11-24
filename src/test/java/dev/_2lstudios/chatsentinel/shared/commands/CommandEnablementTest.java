package dev._2lstudios.chatsentinel.shared.commands;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CommandEnablementTest {
    @Test
    public void absentKey_defaultsToEnabled() {
        CommandEnablement enablement = from(new HashMap<String, Boolean>());

        assertTrue(enablement.isEnabled("mutechat"));
        assertTrue(enablement.isEnabled("/MuteChat"));
        assertTrue(enablement.isEnabled("never-configured"));
    }

    @Test
    public void configuredFalse_isRespectedAndCached() {
        Map<String, Boolean> values = new HashMap<String, Boolean>();
        values.put("commands.mutechat.enabled", Boolean.FALSE);
        CommandEnablement enablement = from(values);

        assertFalse(enablement.isEnabled("mutechat"));
        assertFalse(enablement.isEnabled("/mutechat"));
        assertTrue(enablement.isEnabled("servermute"));
    }

    @Test
    public void filterEnabled_dropsDisabledNamesAndPreservesOrder() {
        Map<String, Boolean> values = new HashMap<String, Boolean>();
        values.put("commands.muteall.enabled", Boolean.FALSE);
        values.put("commands.socialspy.enabled", Boolean.FALSE);
        CommandEnablement enablement = from(values);

        List<String> result = enablement.filterEnabled("muteall", "autocorrect", "socialspy", "sspy");

        assertEquals(Arrays.asList("autocorrect", "sspy"), result);
    }

    @Test
    public void subcommandKeys_areRespected() {
        Map<String, Boolean> values = new HashMap<String, Boolean>();
        values.put("commands.reload.enabled", Boolean.FALSE);
        values.put("commands.regex.enabled", Boolean.FALSE);
        CommandEnablement enablement = from(values);

        assertFalse(enablement.isEnabled("reload"));
        assertFalse(enablement.isEnabled("regex"));
        assertTrue(enablement.isEnabled("help"));
        assertTrue(enablement.isEnabled("status"));
    }

    @Test
    public void allEnabled_returnsTrueForEveryCommand() {
        CommandEnablement enablement = CommandEnablement.allEnabled();

        for (String command : CommandEnablement.KNOWN_COMMANDS) {
            assertTrue(enablement.isEnabled(command));
        }
        assertTrue(enablement.isEnabled("anything"));
    }

    private static CommandEnablement from(final Map<String, Boolean> values) {
        return new CommandEnablement(new BiFunction<String, Boolean, Boolean>() {
            @Override
            public Boolean apply(final String path, final Boolean defaultValue) {
                return values.containsKey(path) ? values.get(path) : defaultValue;
            }
        });
    }
}
