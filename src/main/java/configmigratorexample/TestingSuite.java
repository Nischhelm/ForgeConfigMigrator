package configmigratorexample;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import configmigrator.ConfigMigrator;
import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.versioning.ArtifactVersion;
import net.minecraftforge.fml.common.versioning.DefaultArtifactVersion;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Checks the results of the example migrations and the helpers. Look for "ConfigMigratorExample" in the log.
 */
public class TestingSuite {

	private static final Logger LOGGER = LogManager.getLogger("ConfigMigratorExample");

	private static int failures = 0;

	/**
	 * Has to run after both example configs were loaded.
	 */
	public static void runTests() throws IOException {
		testAnnotationConfig();
		testManualConfig();
		testHelpers();

		if (failures == 0) {
			LOGGER.info("ConfigMigratorExample: ALL TESTS PASSED");
		} else {
			LOGGER.error("ConfigMigratorExample: {} TEST(S) FAILED", failures);
		}
	}

	private static void testAnnotationConfig() throws IOException {
		check("renamed property", 42, ExampleConfig.renamedValue);
		Map<String, Integer> expectedWeights = new HashMap<>();
		expectedWeights.put("a", 1);
		expectedWeights.put("b", 2);
		check("list to map", expectedWeights, new HashMap<>(ExampleConfig.weights));
		check("moved category", true, ExampleConfig.subCategory.flag);
		Map<String, String[]> expectedGroups = new HashMap<>();
		expectedGroups.put("a", new String[] { "x", "y", "w" });
		expectedGroups.put("b", new String[] { "z" });
		check("list to map of arrays keys", expectedGroups.keySet(), ExampleConfig.groups.keySet());
		for (String key : expectedGroups.keySet()) {
			check("list to map of arrays " + key, expectedGroups.get(key), ExampleConfig.groups.get(key));
		}
		check("moved property", "moved", ExampleConfig.subCategory.movedIn);
		check("moved properties int", 8, ExampleConfig.subCategory.batchInt);
		check("moved properties string", "batch", ExampleConfig.subCategory.batchString);
		check("merged toggles with one off", false, ExampleConfig.mergedOff);
		check("merged toggles all on", true, ExampleConfig.mergedOn);
		check("split to list", new String[] { "a", "b", "c" }, ExampleConfig.splitList);
		check("merged sum with start value, broken value and wrong type skipped", 15, ExampleConfig.mergedSum);

		String file = readFile(ConfigMigratorExample.MODID);
		check("version written", true, file.contains("~CONFIG_VERSION: " + ExampleConfig.VERSION));
		check("removed property gone from file", false, file.contains("S:obsolete"));
		check("old category gone from file", false, file.contains("oldsub {"));
		check("old list gone from file", false, file.contains("S:weightList"));
		check("old list of groups gone from file", false, file.contains("S:groupList"));
		check("merged properties gone from file", false, file.contains("B:toggleOff") || file.contains("I:sumBroken"));
		check("merged property keeps type", true, file.contains("I:\"" + ExampleConfig.MERGED_SUM + "\"=15"));

		check("@Config comment in file", true, file.contains("# " + ExampleConfig.RENAMED_VALUE_COMMENT));
	}

	private static void testManualConfig() throws IOException {
		File file = getFile(ExampleConfiguration.MANUAL_NAME);
		Configuration config = new Configuration(file);
		check("manual renamed category", "x", ExampleConfiguration.value);
		check("manual moved nested category", 3, ExampleConfiguration.deep);
		check("manual old category gone", null, ConfigMigrator.getCategory(config, "first"));
		ConfigCategory second = ConfigMigrator.getCategory(config, "second");
		check("manual moved category not left as child", true, second != null && second.getChildren().isEmpty());

		String content = readFile(ExampleConfiguration.MANUAL_NAME);
		check("manual comment in file", true, content.contains("# " + ExampleConfiguration.VALUE_COMMENT));
		check("manual version in file", true, content.contains("~CONFIG_VERSION: " + ExampleConfiguration.VERSION.getVersion()));

		boolean[] ranAgain = { false };
		ConfigMigrator.loadAndMigrate(file, ExampleConfiguration.VERSION.getVersion(), (cfg, fileVersion) -> ranAgain[0] = true);
		check("manual migration doesn't run twice", false, ranAgain[0]);
	}

	/**
	 * Checks of the helpers that a real migration wouldn't do, on a config without a file: versions, return values and
	 * skipping when the source is missing or the destination already exists.
	 */
	private static void testHelpers() {
		ArtifactVersion version = new DefaultArtifactVersion("1.0");
		check("isOlderThan newer", true, ConfigMigrator.isOlderThan(version, "2.0"));
		check("isOlderThan older", false, ConfigMigrator.isOlderThan(version, "0.9"));
		check("isOlderThan null", true, ConfigMigrator.isOlderThan(null, "0.1"));

		Configuration config = new Configuration();
		config.get("general", "value", 42);
		check("getValue", "42", ConfigMigrator.getValue(config, "general", "value", "fallback"));
		check("getValue fallback", "fallback", ConfigMigrator.getValue(config, "general", "doesNotExist", "fallback"));

		config.get("general", "toggle", true);
		try {
			ConfigMigrator.mergeProperties(config, "general", "x", "wrong", String::concat, "toggle");
			fail("merging with a start value of the wrong type didn't throw");
		} catch (IllegalArgumentException expected) {
			check("merging with a start value of the wrong type throws", true, true);
		}

		check("missing property", null, ConfigMigrator.renameProperty(config, "general", "doesNotExist", "x"));
		check("missing category", null, ConfigMigrator.moveCategory(config, "general.doesnotexist", "general.x"));
		check("missing merge sources", null, ConfigMigrator.mergeProperties(config, "general", "x", "", String::concat, "doesNotExist"));
		check("missing list", null, ConfigMigrator.listToMap(config, "general", "doesNotExist", "=", "x"));
		check("missing split list", null, ConfigMigrator.splitToList(config, "general", "doesNotExist", ";"));

		config.get("general", "conflictA", true);
		config.get("general", "conflictB", true);
		check("rename onto existing property skipped", null, ConfigMigrator.renameProperty(config, "general", "conflictA", "conflictB"));
		check("rename onto existing property keeps source", true, ConfigMigrator.getProperty(config, "general", "conflictA") != null);
		check("merge onto existing property skipped", null, ConfigMigrator.mergeProperties(config, "general", "conflictB", true, Boolean::logicalAnd, "conflictA"));
		check("merge onto existing property keeps source", true, ConfigMigrator.getProperty(config, "general", "conflictA") != null);

		config.get("general", "blockedList", new String[] { "k=v" });
		config.get("general.blockedmap", "existing", 1);
		check("list to existing map skipped", null, ConfigMigrator.listToMap(config, "general", "blockedList", "=", "blockedMap"));
		check("list to existing map keeps list", true, ConfigMigrator.getProperty(config, "general", "blockedList") != null);

		config.getCategory("general.othersub");
		check("move onto existing category skipped", null, ConfigMigrator.moveCategory(config, "general.blockedmap", "general.othersub"));
		check("move onto existing category keeps source", true, ConfigMigrator.getCategory(config, "general.blockedmap") != null);
	}

	private static void check(String name, Object expected, Object actual) {
		if (Objects.deepEquals(expected, actual)) {
			LOGGER.info("ConfigMigratorExample: PASS {}", name);
		} else {
			fail(name + ": expected " + toString(expected) + " but got " + toString(actual));
		}
	}

	private static void fail(String message) {
		failures++;
		LOGGER.error("ConfigMigratorExample: FAIL {}", message);
	}

	private static String toString(Object o) {
		return o instanceof Object[] ? Arrays.toString((Object[]) o) : String.valueOf(o);
	}

	private static File getFile(String name) {
		return new File(Loader.instance().getConfigDir(), name + ".cfg");
	}

	static void writeFile(String name, String... lines) throws IOException {
		Files.write(getFile(name).toPath(), Arrays.asList(lines), StandardCharsets.UTF_8);
	}

	private static String readFile(String name) throws IOException {
		return new String(Files.readAllBytes(getFile(name).toPath()), StandardCharsets.UTF_8);
	}

}
