package dev._2lstudios.chatsentinel.shared.text;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WarningDeliverySettingsTest {
    @Test
    public void twoArgConstructor_defaultsToEnabled() {
        WarningDeliverySettings settings = new WarningDeliverySettings(true, false);

        assertTrue(settings.isEnabled());
        assertTrue(settings.isMessageEnabled());
        assertFalse(settings.isActionBarEnabled());
    }

    @Test
    public void threeArgConstructor_respectsEnabledFlag() {
        WarningDeliverySettings settings = new WarningDeliverySettings(false, true, true);

        assertFalse(settings.isEnabled());
        assertTrue(settings.isMessageEnabled());
        assertTrue(settings.isActionBarEnabled());
    }
}
