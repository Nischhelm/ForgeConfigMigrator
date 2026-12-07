package configmigratorexample;

import java.io.File;
import java.io.IOException;

import javax.annotation.Nullable;

import configmigrator.ConfigMigrator;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.common.versioning.ArtifactVersion;

/**
 * A config using forges {@link Configuration} system instead of the annotations.
 */
public class ExampleConfiguration {

	public static final String MANUAL_NAME = ConfigMigratorExample.MODID + "_manual";
	public static final Version VERSION = Version.V3;

	public enum Version {
		/* V1 was unnamed */ V2("2"), V3("3");
		final String version;
		Version(String version) { this.version = version; }
		public String getVersion() { return this.version; }
	}

	// v1: first S:value=
	// v2: second S:value=
	// v3: second S:Value=
	public static String value = "default";
	public static final String VALUE_COMMENT = "This value gets moved and renamed";

	// v1: first.nested I:deep=
	// v2: second.nested I:deep=
	// v3: third.deeper.nested I:Deep=
	public static int deep = 0;
	public static final String DEEP_COMMENT = "This value gets moved into a deeper category and renamed";

	public static Configuration load(File file) {
		// Instead of `new Configuration(file);`
		Configuration config = ConfigMigrator.loadAndMigrate(file, VERSION.getVersion(), ExampleConfiguration::migrate);

		// read/create config values
		value = config.getString("Value", "second", "default", VALUE_COMMENT);
		deep = config.getInt("Deep", "third.deeper.nested", 0, 0, 100, DEEP_COMMENT);

		// loadAndMigrate doesn't save by itself, but a migration counts as a change
		if (config.hasChanged()) {
			config.save();
		}
		return config;
	}

	/**
	 * Files without a version marker, like the one written by
	 * {@link #writeOldFile}, have a null fileVersion and count as older than every version.
	 */
	public static void migrate(Configuration config, @Nullable ArtifactVersion fileVersion) {
		if (ConfigMigrator.isOlderThan(fileVersion, Version.V2.getVersion())) {
			// Move the entire first category to second
			ConfigMigrator.renameCategory(config, "first", "second");
		}
		if (ConfigMigrator.isOlderThan(fileVersion, Version.V3.getVersion())) {
			// Rename value to Value
			ConfigMigrator.renameProperty(config, "second", "value", "Value");

			// Move second.nested to third.nested.deeper
			ConfigMigrator.moveCategory(config, "second.nested", "third.deeper.nested");
			// rename deep to Deep
			ConfigMigrator.renameProperty(config, "third.deeper.nested", "deep", "Deep");
		}
	}

	/**
	 * Test setup: writes the file as an old version would have, before it had a version marker.
	 */
	static void writeOldFile() throws IOException {
		TestingSuite.writeFile(MANUAL_NAME,
				"first {",
				"    S:value=x",
				"    nested {",
				"        I:deep=3",
				"    }",
				"}");
	}

}
