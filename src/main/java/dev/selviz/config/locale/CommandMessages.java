package dev.selviz.config.locale;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import net.kyori.adventure.text.Component;
import sawfowl.localeapi.api.Translation;

@ConfigSerializable
public class CommandMessages implements Translation {

    public static CommandMessages createRu() {
        CommandMessages messages = new CommandMessages();
        messages.reload = messages.deserialize("&aПлагин перезагружен.");
        messages.onlyPlayer = messages.deserialize("&cЭта команда предназначена только для игроков.");
        messages.enabled = messages.deserialize("&aПоказ выделения включён.");
        messages.disabled = messages.deserialize("&7Показ выделения выключен.");
        return messages;
    }

    public CommandMessages() {}

    @Setting("Reload")
    private Component reload = deserialize("&aThe plugin has been reloaded.");
    @Setting("OnlyPlayer")
    private Component onlyPlayer = deserialize("&cThis command is intended for players only.");
    @Setting("Enabled")
    private Component enabled = deserialize("&aHighlighting is enabled.");
    @Setting("Disabled")
    private Component disabled = deserialize("&7Highlighting is disabled.");

    public Component getReload() {
        return reload;
    }

    public Component getOnlyPlayer() {
        return onlyPlayer;
    }

    public Component getStatus(boolean enabled) {
        return enabled ? this.enabled : disabled;
    }

}
