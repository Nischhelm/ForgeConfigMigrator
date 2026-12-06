package configmigratortest;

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
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Writes old config files on every launch, migrates them and checks the result in preInit.
 * Look for "ConfigMigratorTest" in the log.
 */
@Mod(modid = ConfigMigratorTest.MODID, name = "ConfigMigrator Test", version = "1.0")
public class ConfigMigratorTest {

	public static final String MODID = "configmigratortest";
	public static final String VERSIONED_NAME = MODID + "_versioned";
	public static final String MANUAL_NAME = MODID + "_manual";
	public static final String COMMENTS_NAME = MODID + "_comments";
	private static final Logger LOGGER = LogManager.getLogger("ConfigMigratorTest");

	private static boolean migrationRan = false;
	private static int failures = 0;

	public ConfigMigratorTest() throws IOException {
		writeFile(MODID, "~CONFIG_VERSION: 1.0",
				"general {",
				"    I:oldValue=42",
				"    S:movedOut=moved",
				"    S:splitList=a; b;;c",
				"    I:batchInt=8",
				"    S:batchString=batch",
				"    B:toggleOn=true",
				"    B:toggleOff=false",
				"    B:toggleOn2=true",
				"    B:toggleOn3=true",
				"    I:sumA=2",
				"    I:sumB=3",
				"    I:sumBroken=abc",
				"    S:sumWrongType=4",
				"    B:toggleWrongStart=true",
				"    B:conflictA=true",
				"    B:conflictB=true",
				"    S:obsolete=gone",
				"    S:weightList <",
				"        a=1",
				"        b = 2",
				"        broken",
				"     >",
				"    S:groupList <",
				"        a, x, y",
				"        b,z",
				"        a, w",
				"        ",
				"        brokenGroup",
				"     >",
				"    S:blockedList <",
				"        k=v",
				"     >",
				"    blockedmap {",
				"        S:existing=1",
				"    }",
				"    oldsub {",
				"        B:flag=true",
				"    }",
				"}");
		writeFile(VERSIONED_NAME, "general {", "    I:value=5", "}");
		writeFile(COMMENTS_NAME, "general {", "    S:value=old", "}");
		writeFile(MANUAL_NAME,
				"first {",
				"    S:value=x",
				"    nested {",
				"        I:deep=3",
				"    }",
				"}");

		ConfigMigrator.migrateAnnotationConfig(MODID, TestConfig.VERSION, (config, fileVersion) -> {
			migrationRan = true;
			check("file version", "1.0", String.valueOf(fileVersion));
			check("isOlderThan 2.0", true, ConfigMigrator.isOlderThan(fileVersion, "2.0"));
			check("isOlderThan 0.9", false, ConfigMigrator.isOlderThan(fileVersion, "0.9"));
			check("isOlderThan null", true, ConfigMigrator.isOlderThan(null, "0.1"));

			check("getValue", "42", ConfigMigrator.getValue(config, "general", "oldValue", "fallback"));
			check("getValue fallback", "fallback", ConfigMigrator.getValue(config, "general", "doesNotExist", "fallback"));

			ConfigMigrator.renameProperty(config, "general", "oldValue", "renamedValue");
			ConfigMigrator.listToMap(config, "general", "weightList", "=", "weights");
			ConfigMigrator.listToMapOfArrays(config, "general", "groupList", ",", ",", "groups");
			ConfigMigrator.moveCategory(config, "general.oldsub", "general.sub");
			ConfigMigrator.moveProperty(config, "general", "movedOut", "general.sub", "movedIn");
			ConfigMigrator.moveProperties(config, "general", "general.sub", "batchInt", "batchString", "doesNotExist");
			ConfigMigrator.mergeProperties(config, "general", "mergedOff", true, Boolean::logicalAnd, "toggleOn", "toggleOff", "doesNotExist");
			ConfigMigrator.mergeProperties(config, "general", "mergedOn", true, Boolean::logicalAnd, "toggleOn2", "toggleOn3");
			ConfigMigrator.mergeProperties(config, "general", "mergedSum", 10, Integer::sum, "sumA", "sumB", "sumBroken", "sumWrongType");
			try {
				ConfigMigrator.mergeProperties(config, "general", "x", "wrong", String::concat, "toggleWrongStart");
				fail("merging with a start value of the wrong type didn't throw");
			} catch (IllegalArgumentException expected) {
				check("merging with a start value of the wrong type throws", true, true);
			}
			ConfigMigrator.removeProperty(config, "general", "toggleWrongStart");
			ConfigMigrator.removeProperty(config, "general", "obsolete");
			ConfigMigrator.splitToList(config, "general", "splitList", ";");
			check("missing split list", null, ConfigMigrator.splitToList(config, "general", "doesNotExist", ";"));

			check("missing property", null, ConfigMigrator.renameProperty(config, "general", "doesNotExist", "x"));
			check("missing category", null, ConfigMigrator.moveCategory(config, "general.doesnotexist", "general.x"));
			check("missing merge sources", null, ConfigMigrator.mergeProperties(config, "general", "x", "", String::concat, "doesNotExist"));
			check("missing list", null, ConfigMigrator.listToMap(config, "general", "doesNotExist", "=", "x"));

			check("rename onto existing property skipped", null, ConfigMigrator.renameProperty(config, "general", "conflictA", "conflictB"));
			check("rename onto existing property keeps source", true, ConfigMigrator.getProperty(config, "general", "conflictA") != null);
			check("merge onto existing property skipped", null, ConfigMigrator.mergeProperties(config, "general", "conflictB", true, Boolean::logicalAnd, "conflictA"));
			check("merge onto existing property keeps source", true, ConfigMigrator.getProperty(config, "general", "conflictA") != null);
			check("list to existing map skipped", null, ConfigMigrator.listToMap(config, "general", "blockedList", "=", "blockedMap"));
			check("list to existing map keeps list", true, ConfigMigrator.getProperty(config, "general", "blockedList") != null);
			config.getCategory("general.othersub");
			check("move onto existing category skipped", null, ConfigMigrator.moveCategory(config, "general.blockedmap", "general.othersub"));
			check("move onto existing category keeps source", true, ConfigMigrator.getCategory(config, "general.blockedmap") != null);
			ConfigMigrator.removeCategory(config, "general.othersub");
			ConfigMigrator.removeCategory(config, "general.blockedmap");
			ConfigMigrator.removeProperty(config, "general", "blockedList");
			ConfigMigrator.removeProperty(config, "general", "conflictA");
			ConfigMigrator.removeProperty(config, "general", "conflictB");
		});
	}

	@Mod.EventHandler
	public void preInit(FMLPreInitializationEvent event) throws IOException {
		check("migration ran", true, migrationRan);
		check("renamed property", 42, TestConfig.renamedValue);
		Map<String, Integer> expectedWeights = new HashMap<>();
		expectedWeights.put("a", 1);
		expectedWeights.put("b", 2);
		check("list to map", expectedWeights, new HashMap<>(TestConfig.weights));
		check("moved category", true, TestConfig.sub.flag);
		Map<String, String[]> expectedGroups = new HashMap<>();
		expectedGroups.put("a", new String[] { "x", "y", "w" });
		expectedGroups.put("b", new String[] { "z" });
		check("list to map of arrays keys", expectedGroups.keySet(), TestConfig.groups.keySet());
		for (String key : expectedGroups.keySet()) {
			check("list to map of arrays " + key, expectedGroups.get(key), TestConfig.groups.get(key));
		}
		check("moved property", "moved", TestConfig.sub.movedIn);
		check("moved properties int", 8, TestConfig.sub.batchInt);
		check("moved properties string", "batch", TestConfig.sub.batchString);
		check("merged toggles with one off", false, TestConfig.mergedOff);
		check("merged toggles all on", true, TestConfig.mergedOn);
		check("split to list", new String[] { "a", "b", "c" }, TestConfig.splitList);
		check("merged sum with start value, broken value and wrong type skipped", 15, TestConfig.mergedSum);

		String file = readFile(MODID);
		check("version written", true, file.contains("~CONFIG_VERSION: " + TestConfig.VERSION));
		check("removed property gone from file", false, file.contains("obsolete"));
		check("old category gone from file", false, file.contains("oldsub"));
		check("old list gone from file", false, file.contains("weightList"));
		check("old list of groups gone from file", false, file.contains("groupList"));
		check("merged properties gone from file", false, file.contains("toggleOff") || file.contains("sumBroken"));
		check("merged property keeps type", true, file.contains("I:mergedSum=15"));

		check("versioned config value", 5, TestVersionedConfig.value);
		ConfigMigrator.setAnnotationConfigVersion(VERSIONED_NAME, "1.5");
		check("version set after load", true, readFile(VERSIONED_NAME).contains("~CONFIG_VERSION: 1.5"));

		check("@Config comment in file", true, file.contains("# " + TestConfig.RENAMED_VALUE_COMMENT));

		testManualConfig();
		testManualConfigComments();

		if (failures == 0) {
			LOGGER.info("ConfigMigratorTest: ALL TESTS PASSED");
		} else {
			LOGGER.error("ConfigMigratorTest: {} TEST(S) FAILED", failures);
		}
	}

	private static void testManualConfig() {
		File file = getFile(MANUAL_NAME);
		boolean[] ran = { false };
		Configuration config = ConfigMigrator.loadAndMigrate(file, "3", (cfg, fileVersion) -> {
			ran[0] = true;
			check("manual file version", null, fileVersion);
			ConfigMigrator.renameCategory(cfg, "first", "second");
			ConfigMigrator.moveCategory(cfg, "second.nested", "third.deeper.nested");
		});
		check("manual migration ran", true, ran[0]);
		check("manual migrated config counts as changed", true, config.hasChanged());
		config.save();
		check("manual renamed category", "x", config.getCategory("second").get("value").getString());
		check("manual moved nested category", 3, config.getCategory("third.deeper.nested").get("deep").getInt());
		check("manual old category gone", null, ConfigMigrator.getCategory(config, "first"));
		ConfigCategory second = ConfigMigrator.getCategory(config, "second");
		check("manual moved category not left as child", true, second != null && second.getChildren().isEmpty());

		boolean[] ranAgain = { false };
		ConfigMigrator.loadAndMigrate(file, "3", (cfg, fileVersion) -> ranAgain[0] = true);
		check("manual migration doesn't run twice", false, ranAgain[0]);
	}

	private static void testManualConfigComments() throws IOException {
		Configuration config = ConfigMigrator.loadAndMigrate(getFile(COMMENTS_NAME), "2", (cfg, fileVersion) -> {
		});
		config.get("general", "value", "default", "Manual comment");
		if (config.hasChanged()) {
			config.save();
		}
		String file = readFile(COMMENTS_NAME);
		check("manual comment in file", true, file.contains("# Manual comment"));
		check("manual version in file", true, file.contains("~CONFIG_VERSION: 2"));
	}

	private static void check(String name, Object expected, Object actual) {
		if (Objects.deepEquals(expected, actual)) {
			LOGGER.info("ConfigMigratorTest: PASS {}", name);
		} else {
			fail(name + ": expected " + toString(expected) + " but got " + toString(actual));
		}
	}

	private static void fail(String message) {
		failures++;
		LOGGER.error("ConfigMigratorTest: FAIL {}", message);
	}

	private static String toString(Object o) {
		return o instanceof Object[] ? Arrays.toString((Object[]) o) : String.valueOf(o);
	}

	private static File getFile(String name) {
		return new File(Loader.instance().getConfigDir(), name + ".cfg");
	}

	private static void writeFile(String name, String... lines) throws IOException {
		Files.write(getFile(name).toPath(), Arrays.asList(lines), StandardCharsets.UTF_8);
	}

	private static String readFile(String name) throws IOException {
		return new String(Files.readAllBytes(getFile(name).toPath()), StandardCharsets.UTF_8);
	}

}
