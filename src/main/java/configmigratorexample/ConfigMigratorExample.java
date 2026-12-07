package configmigratorexample;

import java.io.File;
import java.io.IOException;

import configmigrator.ConfigMigrator;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * Example and test mod for {@link ConfigMigrator}. It writes config files of an older version on every launch, migrates
 * them and checks the results in preInit with {@link TestingSuite}.
 * <ul>
 * <li>{@link ExampleConfig}: migrating a {@code @Config} class</li>
 * <li>{@link ExampleConfiguration}: migrating a manually created {@link Configuration}</li>
 * </ul>
 */
@Mod(
		modid = ConfigMigratorExample.MODID,
		name = ConfigMigratorExample.MODNAME,
		version = ConfigMigratorExample.MODVERSION
)
public class ConfigMigratorExample {

	public static final String MODID = "configmigratorexample";
	public static final String MODNAME = "ConfigMigrator Example";
	public static final String MODVERSION = "1.0";

	public static Configuration modConfiguration; // handle for the manual configuration object

	public ConfigMigratorExample() throws IOException {
		// Pretend these files were written by an older version of the mod
		ExampleConfig.writeOldFile();
		ExampleConfiguration.writeOldFile();

		// Has to be called from the constructor of the @Mod class
		// if you only want to set a version you can use ConfigMigrator.setAnnotationConfigVersion instead
		ConfigMigrator.migrateAnnotationConfig(MODID, ExampleConfig.VERSION, ExampleConfig::migrate);
	}

	@Mod.EventHandler
	public void preInit(FMLPreInitializationEvent event) throws IOException {
		modConfiguration = ExampleConfiguration.load(new File(event.getModConfigurationDirectory(), ExampleConfiguration.MANUAL_NAME + ".cfg"));

		TestingSuite.runTests();
	}

}
