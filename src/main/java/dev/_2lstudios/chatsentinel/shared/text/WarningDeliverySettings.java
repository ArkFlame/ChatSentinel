package dev._2lstudios.chatsentinel.shared.text;

public final class WarningDeliverySettings {
	private final boolean enabled;
	private final boolean messageEnabled;
	private final boolean actionBarEnabled;

	public WarningDeliverySettings(boolean messageEnabled, boolean actionBarEnabled) {
		this(true, messageEnabled, actionBarEnabled);
	}

	public WarningDeliverySettings(boolean enabled, boolean messageEnabled, boolean actionBarEnabled) {
		this.enabled = enabled;
		this.messageEnabled = messageEnabled;
		this.actionBarEnabled = actionBarEnabled;
	}

	public boolean isEnabled() {
		return enabled;
	}

	public boolean isMessageEnabled() {
		return messageEnabled;
	}

	public boolean isActionBarEnabled() {
		return actionBarEnabled;
	}
}
