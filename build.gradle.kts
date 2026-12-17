import org.spongepowered.gradle.plugin.config.PluginLoaders
import org.spongepowered.plugin.metadata.model.PluginDependency

plugins {
    `java-library`
    id("org.spongepowered.gradle.plugin") version "2.5.1"
    // Классы Minecraft (Mojang-имена) для компиляции: пакеты отправляются напрямую.
    id("org.spongepowered.gradle.vanilla") version "0.3.2-SNAPSHOT"
}

group = "dev.selviz"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://maven.enginehub.org/repo/") {
        name = "enginehub"
    }
}

dependencies {
    // Только для компиляции: WorldEdit на сервере ставится отдельным плагином.
    // 7.4.5–7.4.6 — последние сборки WorldEdit под Sponge API 12 (Minecraft 1.21/1.21.1).
    compileOnly("com.sk89q.worldedit:worldedit-core:7.4.5")
    implementation(fileTree("libs") { include("*.jar") })
}

sponge {
    apiVersion("20.0.0-SNAPSHOT")
    minecraftVersion("26.2")
    license("MIT")
    loader {
        name(PluginLoaders.JAVA_PLAIN)
        version("1.0")
    }
    plugin("we_selection_display") {
        displayName("WE Selection Display")
        entrypoint("dev.selviz.SelectionDisplayPlugin")
        description("Показывает игроку его выделение WorldEdit клиентскими display-сущностями (block_display).")
        dependency("spongeapi") {
            loadOrder(PluginDependency.LoadOrder.AFTER)
            optional(false)
        }
        dependency("worldedit") {
            // Диапазон версий в формате Maven. WorldEdit для Sponge API 20 — это 7.4.5–7.4.6,
            // версия в его метаданных выглядит как "7.4.5+<коммит>".
            version("[7.4.5,)")
            loadOrder(PluginDependency.LoadOrder.AFTER)
            optional(false)
        }
        dependency("localeapi") {
            version("[7.1,)")
            loadOrder(PluginDependency.LoadOrder.AFTER)
            optional(false)
        }
        dependency("regionguard") {
            version("[4.5,)")
            loadOrder(PluginDependency.LoadOrder.AFTER)
            optional(true)
        }
    }
}

minecraft {
    version("26.2")
}

val javaTarget = 25
java {
    sourceCompatibility = JavaVersion.toVersion(javaTarget)
    targetCompatibility = JavaVersion.toVersion(javaTarget)
    if (JavaVersion.current() < JavaVersion.toVersion(javaTarget)) {
        toolchain.languageVersion.set(JavaLanguageVersion.of(javaTarget))
    }
}

tasks.withType(JavaCompile::class).configureEach {
    options.encoding = "UTF-8"
    options.release.set(javaTarget)
}

tasks.withType(AbstractArchiveTask::class).configureEach {
    isReproducibleFileOrder = true
    isPreserveFileTimestamps = false
}
