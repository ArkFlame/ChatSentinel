package dev._2lstudios.chatsentinel.shared.commands;

import dev._2lstudios.chatsentinel.shared.chat.ChatNotificationManager;
import dev._2lstudios.chatsentinel.shared.chat.ChatPlayer;
import dev._2lstudios.chatsentinel.shared.chat.ChatPlayerManager;
import dev._2lstudios.chatsentinel.shared.config.MutableModuleConfigStore;
import dev._2lstudios.chatsentinel.shared.filter.FilterCompileError;
import dev._2lstudios.chatsentinel.shared.filter.FilterCompileReport;
import dev._2lstudios.chatsentinel.shared.filter.FilterCompileStatus;
import dev._2lstudios.chatsentinel.shared.filter.UserRegexAddService;
import dev._2lstudios.chatsentinel.shared.modules.MessagesModule;
import dev._2lstudios.chatsentinel.shared.modules.ModerationModule;
import dev._2lstudios.chatsentinel.shared.modules.ModuleManager;
import dev._2lstudios.chatsentinel.shared.platform.ChatPlatform;
import dev._2lstudios.chatsentinel.shared.platform.ChatUser;
import dev._2lstudios.chatsentinel.shared.platform.CommandActor;
import dev._2lstudios.chatsentinel.shared.socialspy.SocialSpyModuleId;
import dev._2lstudios.chatsentinel.shared.socialspy.SocialSpyService;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class ChatSentinelCommandService {
    private static final List<String> SUBCOMMANDS = Arrays.asList(
            "help", "reload", "status", "selftest", "clear", "notify", "spy",
            "module", "regex", "mutechat", "servermute", "muteall", "muteserver", "autocorrect", "correction", "socialspy", "sspy");
    private static final List<String> ON_OFF_TOGGLE_MODES = Arrays.asList("on", "off", "toggle");
    private static final List<String> SOCIALSPY_ARGUMENTS = Arrays.asList("status", "messages", "signs", "books", "anvils", "commands");

    private final ModuleManager moduleManager;
    private final ChatPlayerManager chatPlayerManager;
    private final ChatNotificationManager chatNotificationManager;
    private final ChatPlatform platform;
    private final UserRegexAddService regexAddService;
    private final MutableModuleConfigStore configStore;
    private final SocialSpyService socialSpyService;
    private final CommandEnablement commandEnablement;

    public ChatSentinelCommandService(final ModuleManager moduleManager, final ChatPlayerManager chatPlayerManager,
            final ChatNotificationManager chatNotificationManager, final ChatPlatform platform,
            final UserRegexAddService regexAddService, final MutableModuleConfigStore configStore,
            final SocialSpyService socialSpyService) {
        this(moduleManager, chatPlayerManager, chatNotificationManager, platform, regexAddService, configStore,
                socialSpyService, CommandEnablement.allEnabled());
    }

    public ChatSentinelCommandService(final ModuleManager moduleManager, final ChatPlayerManager chatPlayerManager,
            final ChatNotificationManager chatNotificationManager, final ChatPlatform platform,
            final UserRegexAddService regexAddService, final MutableModuleConfigStore configStore,
            final SocialSpyService socialSpyService, final CommandEnablement commandEnablement) {
        this.moduleManager = moduleManager;
        this.chatPlayerManager = chatPlayerManager;
        this.chatNotificationManager = chatNotificationManager;
        this.platform = platform;
        this.regexAddService = regexAddService;
        this.configStore = configStore;
        this.socialSpyService = socialSpyService;
        this.commandEnablement = commandEnablement;
    }

    /** Returns whether the named plugin command is enabled in the configuration. */
    public boolean isCommandEnabled(final String name) {
        return commandEnablement.isEnabled(name);
    }

    public CommandResult execute(final CommandActor actor, final String label, final String[] args) {
        final String normalizedLabel = normalizeModuleId(label);
        if (!commandEnablement.isEnabled(normalizedLabel)) {
            return CommandResult.handled();
        }
        if ("autocorrect".equals(normalizedLabel) || "correction".equals(normalizedLabel)) {
            handleAutocorrect(actor, args, actor.getLocale(), 0);
            return CommandResult.handled();
        }
        if (isServerMuteAlias(normalizedLabel)) {
            handleServerMute(actor, args, actor.getLocale(), 0, "/" + normalizedLabel);
            return CommandResult.handled();
        }
        if ("socialspy".equals(normalizedLabel) || "sspy".equals(normalizedLabel)) {
            handleSocialSpy(actor, args, actor.getLocale(), 0);
            return CommandResult.handled();
        }
        return execute(actor, args);
    }

    public CommandResult execute(final CommandActor actor, final String[] args) {
        final String lang = actor.getLocale();
        final MessagesModule messagesModule = moduleManager.getMessagesModule();
        final String subcommand = args.length == 0 ? "help" : args[0].toLowerCase();
        if (!commandEnablement.isEnabled(subcommand)) {
            actor.sendMessage(messagesModule.getUnknownCommand(lang));
            return CommandResult.handled();
        }

        if ("help".equals(subcommand)) {
            handleHelp(actor, lang);
        } else if ("status".equals(subcommand)) {
            handleStatus(actor, lang);
        } else if ("selftest".equals(subcommand)) {
            handleSelfTest(actor, lang);
        } else if ("reload".equals(subcommand)) {
            handleReload(actor, lang);
        } else if ("clear".equals(subcommand)) {
            handleClear(actor, args, lang);
        } else if ("notify".equals(subcommand)) {
            handleNotify(actor, lang);
        } else if ("spy".equals(subcommand)) {
            handleSpy(actor, lang);
        } else if ("module".equals(subcommand)) {
            handleModule(actor, args, lang);
        } else if ("regex".equals(subcommand)) {
            handleRegex(actor, args, lang);
        } else if (("mutechat".equals(subcommand) || isServerMuteAlias(subcommand))
                && commandEnablement.isEnabled(subcommand)) {
            handleServerMute(actor, args, lang, 1, "/chatsentinel " + subcommand);
        } else if (("autocorrect".equals(subcommand) || "correction".equals(subcommand))
                && commandEnablement.isEnabled(subcommand)) {
            handleAutocorrect(actor, args, lang, 1);
        } else if (("socialspy".equals(subcommand) || "sspy".equals(subcommand))
                && commandEnablement.isEnabled(subcommand)) {
            handleSocialSpy(actor, args, lang, 1);
        } else {
            actor.sendMessage(messagesModule.getUnknownCommand(lang));
        }
        return CommandResult.handled();
    }

    public List<String> suggest(final CommandActor actor, final String[] args) {
        return suggest(actor, "chatsentinel", args);
    }

    public List<String> suggest(final CommandActor actor, final String label, final String[] args) {
        final String normalizedLabel = normalizeModuleId(label);
        if (!commandEnablement.isEnabled(normalizedLabel)) {
            return Collections.emptyList();
        }
        if ("autocorrect".equals(normalizedLabel) || "correction".equals(normalizedLabel)) {
            return suggestModes(args, 0, ON_OFF_TOGGLE_MODES);
        }
        if (isServerMuteAlias(normalizedLabel)) {
            return suggestModes(args, 0, ON_OFF_TOGGLE_MODES);
        }
        if ("socialspy".equals(normalizedLabel) || "sspy".equals(normalizedLabel)) {
            return suggestModes(args, 0, SOCIALSPY_ARGUMENTS);
        }

        if (args.length == 2 && ("socialspy".equalsIgnoreCase(args[0]) || "sspy".equalsIgnoreCase(args[0]))
                && commandEnablement.isEnabled(args[0])) {
            return suggestModes(args, 1, SOCIALSPY_ARGUMENTS);
        }

        if (args.length == 2 && ("mutechat".equalsIgnoreCase(args[0]) || isServerMuteAlias(args[0]))
                && commandEnablement.isEnabled(args[0])) {
            return suggestModes(args, 1, ON_OFF_TOGGLE_MODES);
        }

        final String prefix = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        final List<String> result = new ArrayList<String>();
        for (String subcommand : SUBCOMMANDS) {
            if (commandEnablement.isEnabled(subcommand) && subcommand.startsWith(prefix)
                    && hasPermission(actor, permissionFor(subcommand))) {
                result.add(subcommand);
            }
        }
        return result;
    }

    private List<String> suggestModes(final String[] args, final int modeIndex, final List<String> modes) {
        final String prefix = args.length <= modeIndex ? "" : args[modeIndex].toLowerCase(Locale.ROOT);
        final List<String> result = new ArrayList<String>();
        for (String mode : modes) {
            if (mode.startsWith(prefix)) {
                result.add(mode);
            }
        }
        return result;
    }

    private void sendIfPermitted(final CommandActor actor, final String permission, final String message) {
        if (!hasPermission(actor, permission)) {
            actor.sendMessage(moduleManager.getMessagesModule().getNoPermission(actor.getLocale()));
            return;
        }
        actor.sendMessage(message);
    }

    private void handleHelp(final CommandActor actor, final String lang) {
        if (!hasPermission(actor, CommandPermission.HELP)) {
            actor.sendMessage(moduleManager.getMessagesModule().getNoPermission(lang));
            return;
        }
        final MessagesModule messagesModule = moduleManager.getMessagesModule();
        actor.sendMessage(messagesModule.getHelpHeader(lang));
        for (String line : messagesModule.getHelpLines(lang).split("\\n")) {
            if (!line.trim().isEmpty() && isHelpLineEnabled(line)) {
                actor.sendMessage(line);
            }
        }
    }

    private boolean isHelpLineEnabled(final String line) {
        final int slash = line.indexOf('/');
        if (slash < 0) {
            return true;
        }
        int end = slash + 1;
        while (end < line.length()) {
            final char character = line.charAt(end);
            if (Character.isWhitespace(character) || character == '|' || character == '['
                    || character == '&' || character == '\u00a7') {
                break;
            }
            end++;
        }
        if (end == slash + 1) {
            return true;
        }
        return commandEnablement.isEnabled(line.substring(slash + 1, end));
    }

    private void handleStatus(final CommandActor actor, final String lang) {
        if (!hasPermission(actor, CommandPermission.HELP)) {
            actor.sendMessage(moduleManager.getMessagesModule().getNoPermission(lang));
            return;
        }
        final MessagesModule messages = moduleManager.getMessagesModule();
        actor.sendMessage(messages.getStatusHeader(lang));
        actor.sendMessage(messages.getStatusPlatform(platform.getPlatformName(), lang));
        actor.sendMessage(messages.getStatusFilters(filterSummary(lang), lang));
        actor.sendMessage(messages.getModuleList(moduleList(), lang));
    }

    private void handleSelfTest(final CommandActor actor, final String lang) {
        if (!hasPermission(actor, CommandPermission.SELFTEST)) {
            actor.sendMessage(moduleManager.getMessagesModule().getNoPermission(lang));
            return;
        }
        final MessagesModule messages = moduleManager.getMessagesModule();
        actor.sendMessage(messages.getSelfTestCommand(lang));
        final ChatUser user = actor.asUserOrNull();
        if (user != null) {
            user.sendMessage(messages.getSelfTestPlayer(lang));
            if (moduleManager.getWarningDeliverySettings().isEnabled()) {
                user.sendWarning(messages.getSelfTestWarning(lang), moduleManager.getWarningDeliverySettings());
            }
        }
    }

    private String filterSummary(final String lang) {
        final MessagesModule messages = moduleManager.getMessagesModule();
        if (moduleManager.getLastCompileReport() == null) {
            return messages.getFiltersNotCompiled(lang);
        }
        final FilterCompileReport report = moduleManager.getLastCompileReport();
        return messages.getFiltersSummary(String.valueOf(report.getFilesCompiled()),
                String.valueOf(report.getExpressionsTotal()), String.valueOf(report.getErrors().size()), lang);
    }

    private void handleReload(final CommandActor actor, final String lang) {
        if (!hasPermission(actor, CommandPermission.RELOAD)) {
            actor.sendMessage(moduleManager.getMessagesModule().getNoPermission(lang));
            return;
        }
        moduleManager.reloadData(createStatus(actor));
        platform.refreshOnlinePlayers(chatPlayerManager, chatNotificationManager, moduleManager.getGeneralModule());
        sendCompileErrors(actor, moduleManager.getLastCompileReport());
        actor.sendMessage(moduleManager.getMessagesModule().getReload(lang));
    }

    private void handleClear(final CommandActor actor, final String[] args, final String lang) {
        if (!hasPermission(actor, CommandPermission.CLEAR)) {
            actor.sendMessage(moduleManager.getMessagesModule().getNoPermission(lang));
            return;
        }
        final String reason = args.length > 1 ? joinArgs(args, 1) : "No reason specified";
        final String[][] placeholders = placeholders(actor.getName(), reason, "0", "0", "");
        final String clearedMessage = moduleManager.getMessagesModule().getCleared(placeholders, lang);
        final String payload = moduleManager.getChatSnapshotModule().buildClearPayload(clearedMessage);
        int cleared = 0;
        int bypassed = 0;
        for (ChatUser user : platform.getOnlineUsers()) {
            if (user.hasPermission(CommandPermission.CLEAR_BYPASS)) {
                user.sendMessage(moduleManager.getMessagesModule().getClearBypassNotice(placeholders, user.getLocale()));
                bypassed++;
            } else {
                user.sendMessage(payload);
                cleared++;
            }
        }
        actor.sendMessage(moduleManager.getMessagesModule().getClearSenderSummary(
                placeholders(actor.getName(), reason, String.valueOf(cleared), String.valueOf(bypassed), ""), lang));
    }

    private void handleNotify(final CommandActor actor, final String lang) {
        if (!hasPermission(actor, CommandPermission.NOTIFY)) {
            actor.sendMessage(moduleManager.getMessagesModule().getNoPermission(lang));
            return;
        }
        final ChatUser user = actor.asUserOrNull();
        if (user == null) {
            actor.sendMessage(moduleManager.getMessagesModule().getUnknownCommand(lang));
            return;
        }
        final ChatPlayer chatPlayer = chatPlayerManager.getPlayer(user);
        if (chatNotificationManager.containsPlayer(chatPlayer)) {
            chatNotificationManager.removePlayer(chatPlayer);
            actor.sendMessage(moduleManager.getMessagesModule().getNotifyDisabled(lang));
        } else {
            chatNotificationManager.addPlayer(chatPlayer);
            actor.sendMessage(moduleManager.getMessagesModule().getNotifyEnabled(lang));
        }
    }

    private void handleSpy(final CommandActor actor, final String lang) {
        if (!hasPermission(actor, moduleManager.getSpyModule().getPermission())) {
            actor.sendMessage(moduleManager.getMessagesModule().getNoPermission(lang));
            return;
        }
        final ChatUser user = actor.asUserOrNull();
        if (user == null) {
            actor.sendMessage(moduleManager.getMessagesModule().getConsoleOnly(lang));
            return;
        }
        final ChatPlayer chatPlayer = chatPlayerManager.getPlayer(user);
        chatPlayer.setSpy(!chatPlayer.isSpy());
        actor.sendMessage(chatPlayer.isSpy()
                ? moduleManager.getMessagesModule().getSpyEnabled(lang)
                : moduleManager.getMessagesModule().getSpyDisabled(lang));
    }

    private void handleModule(final CommandActor actor, final String[] args, final String lang) {
        if (!hasPermission(actor, CommandPermission.MODULE)) {
            actor.sendMessage(moduleManager.getMessagesModule().getNoPermission(lang));
            return;
        }
        if (args.length == 2 && "list".equalsIgnoreCase(args[1])) {
            actor.sendMessage(moduleList());
            return;
        }
        if (args.length == 3 && "toggle".equalsIgnoreCase(args[1])) {
            final String path = modulePath(args[2]);
            if (path == null) {
                actor.sendMessage(moduleManager.getMessagesModule().getUnknownModule(args[2], lang));
                return;
            }
            final boolean currentlyEnabled = isModuleEnabled(args[2]);
            final boolean newEnabled = !currentlyEnabled;
            try {
                configStore.setBoolean(path, newEnabled);
                moduleManager.reloadData(createStatus(actor));
                platform.refreshOnlinePlayers(chatPlayerManager, chatNotificationManager, moduleManager.getGeneralModule());
                actor.sendMessage(moduleManager.getMessagesModule().getModuleState(args[2], newEnabled, lang));
            } catch (IOException exception) {
                actor.sendMessage(moduleManager.getMessagesModule().getSaveFailed(lang));
            }
            return;
        }
        if (args.length == 3 && ("enable".equalsIgnoreCase(args[1]) || "disable".equalsIgnoreCase(args[1]))) {
            final boolean enabled = "enable".equalsIgnoreCase(args[1]);
            final String path = modulePath(args[2]);
            if (path == null) {
                actor.sendMessage(moduleManager.getMessagesModule().getUnknownModule(args[2], lang));
                return;
            }
            try {
                configStore.setBoolean(path, enabled);
                moduleManager.reloadData(createStatus(actor));
                actor.sendMessage(moduleManager.getMessagesModule().getModuleState(args[2], enabled, lang));
            } catch (IOException exception) {
                actor.sendMessage(moduleManager.getMessagesModule().getSaveFailed(lang));
            }
            return;
        }
        actor.sendMessage(moduleManager.getMessagesModule().getUsage(
                "/chatsentinel module list|enable|disable|toggle <module>", lang));
    }

    private boolean isModuleEnabled(final String moduleId) {
        final String id = normalizeModuleId(moduleId);
        if ("blacklist".equals(id)) return moduleManager.getBlacklistModule().isEnabled();
        if ("capitalization".equals(id) || "caps".equals(id)) return moduleManager.getCapitalizationModule().isEnabled();
        if ("cooldown".equals(id)) return moduleManager.getCooldownModule().isEnabled();
        if ("flood".equals(id)) return moduleManager.getFloodModule().isEnabled();
        if ("syntax".equals(id)) return moduleManager.getSyntaxModule().isEnabled();
        if ("whitelist".equals(id)) return moduleManager.getWhitelistModule().isEnabled();
        if ("server-mute".equals(id)) return moduleManager.getServerMuteModule().isEnabled();
        if ("correction".equals(id) || "autocorrect".equals(id)) return moduleManager.getCorrectionModule().isEnabled();
        if ("similarity".equals(id)) return moduleManager.getSimilarityModule().isEnabled();
        if (id.startsWith("blacklist/")) {
            String submoduleId = id.substring("blacklist/".length());
            if (moduleManager.getBlacklistModule().getSettingsRegistry().moduleIds().contains(submoduleId)) {
                return moduleManager.getBlacklistModule().getSettingsRegistry().resolve(submoduleId).isEnabled();
            }
        }
        return false;
    }

    private void handleRegex(final CommandActor actor, final String[] args, final String lang) {
        if (!hasPermission(actor, CommandPermission.REGEX_ADD)) {
            actor.sendMessage(moduleManager.getMessagesModule().getNoPermission(lang));
            return;
        }
        final MessagesModule messages = moduleManager.getMessagesModule();
        if (args.length < 5 || !"add".equalsIgnoreCase(args[1])) {
            actor.sendMessage(messages.getRegexUsage(lang));
            return;
        }
        try {
            final String expression = "common".equalsIgnoreCase(args[3])
                    ? regexAddService.addCommon(args[2], joinArgs(args, 4))
                    : "raw".equalsIgnoreCase(args[3]) ? regexAddService.addRaw(args[2], joinArgs(args, 4)) : null;
            if (expression == null) {
                actor.sendMessage(messages.getRegexUsage(lang));
                return;
            }
            moduleManager.reloadData(createStatus(actor));
            sendCompileErrors(actor, moduleManager.getLastCompileReport());
            actor.sendMessage(messages.getRegexAdded(args[2], expression, lang));
        } catch (IllegalArgumentException | IOException exception) {
            actor.sendMessage(messages.getRegexFailed(exception.getMessage(), lang));
        }
    }

    private void handleServerMute(final CommandActor actor, final String[] args, final String lang,
            final int modeIndex, final String usageCommand) {
        if (!hasPermission(actor, CommandPermission.MUTE)) {
            actor.sendMessage(moduleManager.getMessagesModule().getNoPermission(lang));
            return;
        }

        final String mode = args.length <= modeIndex ? "toggle" : args[modeIndex].toLowerCase(Locale.ROOT);
        final boolean muted;
        if ("on".equals(mode)) {
            muted = true;
        } else if ("off".equals(mode)) {
            muted = false;
        } else if ("toggle".equals(mode)) {
            muted = !moduleManager.getServerMuteModule().isMuted();
        } else {
            actor.sendMessage(moduleManager.getMessagesModule().getUsage(
                    usageCommand + " [on|off|toggle] [reason...]", lang));
            return;
        }

        final String reason = args.length > modeIndex + 1
                ? joinArgs(args, modeIndex + 1)
                : moduleManager.getMessagesModule().getNoReason(lang);
        try {
            configStore.setBoolean("server-mute.muted", muted);
            moduleManager.getServerMuteModule().setMuted(muted);
            final String[][] placeholders = new String[][] {
                    { "%player%", "%reason%" },
                    { actor.getName(), reason }
            };
            final String message = muted
                    ? moduleManager.getMessagesModule().getServerMuteEnabled(placeholders, lang)
                    : moduleManager.getMessagesModule().getServerMuteDisabled(placeholders, lang);
            broadcastServerMuteChange(actor, message);
        } catch (IOException exception) {
            actor.sendMessage(moduleManager.getMessagesModule().getSaveFailed(lang));
        }
    }

    private void broadcastServerMuteChange(final CommandActor actor, final String message) {
        boolean actorReceived = false;
        final ChatUser actorUser = actor.asUserOrNull();
        for (ChatUser user : platform.getOnlineUsers()) {
            user.sendMessage(message);
            if (actorUser != null && actorUser.getUniqueId().equals(user.getUniqueId())) {
                actorReceived = true;
            }
        }
        if (!actorReceived) {
            actor.sendMessage(message);
        }
        platform.sendConsoleMessage(message);
    }

    private boolean hasPermission(final CommandActor actor, final String permission) {
        return actor.hasPermission(permission) || actor.hasPermission(CommandPermission.ADMIN);
    }

    private String permissionFor(final String subcommand) {
        if ("reload".equals(subcommand)) return CommandPermission.RELOAD;
        if ("selftest".equals(subcommand)) return CommandPermission.SELFTEST;
        if ("clear".equals(subcommand)) return CommandPermission.CLEAR;
        if ("notify".equals(subcommand)) return CommandPermission.NOTIFY;
        if ("module".equals(subcommand)) return CommandPermission.MODULE;
        if ("regex".equals(subcommand)) return CommandPermission.REGEX_ADD;
        if ("mutechat".equals(subcommand) || isServerMuteAlias(subcommand)) return CommandPermission.MUTE;
        if ("spy".equals(subcommand)) return moduleManager.getSpyModule().getPermission();
        if ("socialspy".equals(subcommand) || "sspy".equals(subcommand)) return CommandPermission.SOCIALSPY;
        if ("autocorrect".equals(subcommand) || "correction".equals(subcommand)) return CommandPermission.HELP;
        return CommandPermission.HELP;
    }

    private boolean isServerMuteAlias(final String labelOrSubcommand) {
        final String id = normalizeModuleId(labelOrSubcommand);
        return "servermute".equals(id) || "server-mute".equals(id) || "muteall".equals(id)
                || "mute-all".equals(id) || "muteserver".equals(id) || "mute-server".equals(id);
    }

    private String modulePath(final String moduleId) {
        final String id = normalizeModuleId(moduleId);
        if ("blacklist".equals(id)) return "blacklist.enabled";
        if ("capitalization".equals(id) || "caps".equals(id)) return "capitalization.enabled";
        if ("cooldown".equals(id)) return "cooldown.enabled";
        if ("flood".equals(id)) return "flood.enabled";
        if ("syntax".equals(id)) return "syntax.enabled";
        if ("whitelist".equals(id)) return "whitelist.enabled";
        if ("server-mute".equals(id)) return "server-mute.enabled";
        if ("allowed-characters".equals(id)) return "allowed-characters.enabled";
        if ("no-move-chat".equals(id)) return "no-move-chat.enabled";
        if ("correction".equals(id) || "autocorrect".equals(id)) return "correction.enabled";
        if ("similarity".equals(id)) return "similarity.enabled";
        if (id.startsWith("blacklist/")) return "blacklist.modules." + id.substring("blacklist/".length()) + ".enabled";
        if (moduleManager.getBlacklistModule().getSettingsRegistry().moduleIds().contains(id)) return "blacklist.modules." + id + ".enabled";
        return null;
    }

    private String normalizeModuleId(final String moduleId) {
        return moduleId == null ? "" : moduleId.trim().toLowerCase().replace('_', '-');
    }

    private String moduleList() {
        final StringBuilder builder = new StringBuilder();
        appendModule(builder, "blacklist", moduleManager.getBlacklistModule().isEnabled());
        appendModule(builder, "capitalization", moduleManager.getCapitalizationModule().isEnabled());
        appendModule(builder, "cooldown", moduleManager.getCooldownModule().isEnabled());
        appendModule(builder, "flood", moduleManager.getFloodModule().isEnabled());
        appendModule(builder, "syntax", moduleManager.getSyntaxModule().isEnabled());
        appendModule(builder, "whitelist", moduleManager.getWhitelistModule().isEnabled());
        appendModule(builder, "correction", moduleManager.getCorrectionModule().isEnabled());
        appendEntry(builder, "server-mute",
                (moduleManager.getServerMuteModule().isEnabled() ? "enabled" : "disabled")
                        + ", state=" + (moduleManager.getServerMuteModule().isMuted() ? "muted" : "open"));
        final Set<String> moduleIds = moduleManager.getBlacklistModule().getSettingsRegistry().moduleIds();
        final List<String> sortedIds = new ArrayList<String>(moduleIds);
        Collections.sort(sortedIds);
        for (String moduleId : sortedIds) {
            if (!"default".equals(moduleId)) {
                appendModule(builder, "blacklist/" + moduleId,
                        moduleManager.getBlacklistModule().getSettingsRegistry().resolve(moduleId).isEnabled());
            }
        }
        return builder.toString();
    }

    private void appendModule(final StringBuilder builder, final String moduleId, final boolean enabled) {
        appendEntry(builder, moduleId, enabled ? "enabled" : "disabled");
    }

    private void appendEntry(final StringBuilder builder, final String moduleId, final String state) {
        if (builder.length() > 0) {
            builder.append('\n');
        }
        builder.append("- ").append(moduleId).append(": ").append(state);
    }

    private String[][] placeholders(final String player, final String reason, final String cleared, final String bypassed, final String id) {
        return new String[][] {
                { "%player%", "%reason%", "%cleared%", "%bypassed%", "%id%" },
                { player, reason, cleared, bypassed, id }
        };
    }

    private String joinArgs(final String[] args, final int startIndex) {
        final StringBuilder builder = new StringBuilder();
        for (int i = startIndex; i < args.length; i++) {
            if (builder.length() > 0) {
                builder.append(' ');
            }
            builder.append(args[i]);
        }
        return builder.toString();
    }

    private void handleSocialSpy(final CommandActor actor, final String[] args, final String lang, final int moduleIndex) {
        final ChatUser user = actor.asUserOrNull();
        if (user == null) {
            actor.sendMessage(moduleManager.getMessagesModule().getSocialSpyConsoleOnly(lang));
            return;
        }
        if (!socialSpyService.hasAnyPermission(user)) {
            actor.sendMessage(moduleManager.getSocialSpyModule().getNoPermission());
            return;
        }
        if (args.length <= moduleIndex) {
            final boolean enabled = socialSpyService.toggleAllPermitted(user);
            actor.sendMessage(enabled
                    ? moduleManager.getSocialSpyModule().getEnabledAllMessage()
                    : moduleManager.getSocialSpyModule().getDisabledAllMessage());
            return;
        }
        final String requested = args[moduleIndex];
        if ("status".equalsIgnoreCase(requested)) {
            sendLines(actor, socialSpyService.status(user));
            return;
        }
        if (!SocialSpyModuleId.isValid(requested)) {
            actor.sendMessage(moduleManager.getMessagesModule().getSocialSpyUsage(lang));
            return;
        }
        final String moduleId = SocialSpyModuleId.normalize(requested);
        if (!socialSpyService.hasModulePermission(user, moduleId)) {
            actor.sendMessage(moduleManager.getSocialSpyModule().getNoPermission());
            return;
        }
        final boolean enabled = socialSpyService.toggle(user, moduleId);
        actor.sendMessage(enabled
                ? moduleManager.getSocialSpyModule().getEnabledMessage(moduleId)
                : moduleManager.getSocialSpyModule().getDisabledMessage(moduleId));
    }

    private void sendLines(final CommandActor actor, final String message) {
        final String[] lines = message.split("\\n");
        for (String line : lines) {
            actor.sendMessage(line);
        }
    }

    private FilterCompileStatus createStatus(final CommandActor actor) {
        return new FilterCompileStatus(new FilterCompileStatus.MessageSink() {
            @Override
            public void send(final String message) {
                actor.sendMessage(message);
                platform.sendConsoleMessage(message);
            }
        });
    }

    private void sendCompileErrors(final CommandActor actor, final FilterCompileReport report) {
        if (report == null || !report.hasErrors() || !moduleManager.isFilterCompileEnabled()) {
            return;
        }
        int sent = 0;
        for (FilterCompileError error : report.getErrors()) {
            final String message = FilterCompileStatus.formatError(error);
            platform.sendConsoleMessage(message);
            if (sent < 5) {
                actor.sendMessage(message);
                sent++;
            }
        }
    }

    private void handleAutocorrect(final CommandActor actor, final String[] args, final String lang, final int modeIndex) {
        final ChatUser user = actor.asUserOrNull();
        if (user == null) {
            actor.sendMessage(moduleManager.getMessagesModule().getCorrectionConsoleOnly(lang));
            return;
        }

        final ChatPlayer chatPlayer = chatPlayerManager.getPlayer(user);
        final String mode = args.length <= modeIndex ? "toggle" : args[modeIndex].toLowerCase();

        final boolean enabled;
        if ("on".equals(mode) || "enable".equals(mode) || "enabled".equals(mode)) {
            enabled = true;
        } else if ("off".equals(mode) || "disable".equals(mode) || "disabled".equals(mode)) {
            enabled = false;
        } else if ("toggle".equals(mode)) {
            enabled = chatPlayer.toggleCorrectionEnabled();
            actor.sendMessage(enabled
                    ? moduleManager.getMessagesModule().getCorrectionEnabled(lang)
                    : moduleManager.getMessagesModule().getCorrectionDisabled(lang));
            return;
        } else {
            actor.sendMessage(moduleManager.getMessagesModule().getCorrectionUsage(lang));
            return;
        }

        chatPlayer.setCorrectionEnabled(enabled);
        actor.sendMessage(enabled
                ? moduleManager.getMessagesModule().getCorrectionEnabled(lang)
                : moduleManager.getMessagesModule().getCorrectionDisabled(lang));
    }
}
