package com.tonywww.elder_bosses.platforms.config;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.toml.TomlParser;
import com.mojang.logging.LogUtils;
import com.tonywww.elder_bosses.ElderBosses;
import com.tonywww.elder_bosses.arena.MountedScale;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Locale;
//? if forge {
import net.minecraftforge.fml.loading.FMLPaths;
//?} else {
/*import net.neoforged.fml.loading.FMLPaths;
*///?}

/** Entity-type defaults only. An individual rider's attributes belong to the entity and its scripts. */
public record MountedBaseAttributes(double baseHealth, double attackDamage, double movementSpeed,
                                    double followRange, double knockbackResistance, double armor,
                                    double armorToughness) {
    private enum Field {
        BASE_HEALTH(1100, 1, 1_000_000),
        ATTACK_DAMAGE(18, 0, 2048),
        MOVEMENT_SPEED(MountedScale.distance(0.31), 0, 4),
        FOLLOW_RANGE(MountedScale.FLOOR_RADIUS + MountedScale.ENGAGEMENT_RADIUS, 1, 2048),
        KNOCKBACK_RESISTANCE(0.85, 0, 1),
        ARMOR(16, 0, 30),
        ARMOR_TOUGHNESS(8, 0, 20);

        final String key = name().toLowerCase(Locale.ROOT);
        final double initial, min, max;

        Field(double initial, double min, double max) {
            this.initial = initial;
            this.min = min;
            this.max = max;
        }

        double read(UnmodifiableConfig root) {
            Object value = root.getRaw("mounted_trial.attributes." + key);
            if (!(value instanceof Number number) || !Double.isFinite(number.doubleValue())) return initial;
            return Math.max(min, Math.min(max, number.doubleValue()));
        }
    }

    static void register(LocalizedConfigBuilder builder) {
        builder.push("attributes");
        for (var field : Field.values()) {
            builder.worldRestart().defineInRange(field.key, field.initial, field.min, field.max);
        }
        builder.pop();
    }

    public static MountedBaseAttributes read(UnmodifiableConfig root) {
        return new MountedBaseAttributes(Field.BASE_HEALTH.read(root), Field.ATTACK_DAMAGE.read(root),
                Field.MOVEMENT_SPEED.read(root), Field.FOLLOW_RANGE.read(root), Field.KNOCKBACK_RESISTANCE.read(root),
                Field.ARMOR.read(root), Field.ARMOR_TOUGHNESS.read(root));
    }

    /** The attribute event precedes COMMON loading. Read once without creating or correcting the file. */
    public static MountedBaseAttributes forRegistration() {
        var file = FMLPaths.CONFIGDIR.get().resolve(ElderBosses.COMMON_CONFIG_FILE);
        if (Files.isRegularFile(file)) {
            try (var reader = Files.newBufferedReader(file)) {
                return read(new TomlParser().parse(reader));
            } catch (IOException | ParsingException ex) {
                LogUtils.getLogger().warn("Using default Putrescent Knight attributes because {} could not be read", file, ex);
            }
        }
        return read(Config.inMemory());
    }
}
