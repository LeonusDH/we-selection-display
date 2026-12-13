package dev.selviz.config.locale;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import sawfowl.localeapi.api.Translation;

@ConfigSerializable
public class LocaleConfig implements Translation {

    public static LocaleConfig createRu() {
        LocaleConfig config = new LocaleConfig();
        config.commandMessages = CommandMessages.createRu();
        config.configComments = ConfigComments.createRu();
        return config;
    }

    public LocaleConfig() {}

    @Setting("CommandMessages")
    private CommandMessages commandMessages = new CommandMessages();
    @Setting("ConfigComments")
    private ConfigComments configComments = new ConfigComments();

    public CommandMessages getCommandMessages() {
        return commandMessages;
    }

    public ConfigComments getConfigComments() {
        return configComments;
    }

}
