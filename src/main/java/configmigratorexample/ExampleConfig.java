package configmigratorexample;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import javax.annotation.Nullable;

import configmigrator.ConfigMigrator;
import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.common.versioning.ArtifactVersion;

/**
 * Current (2.0) layout of the example config. The comments on the fields say what they were in 1.0, the version of the
 * old file that {@link #writeOldFile()} writes.
 */
@Config(
		modid = ConfigMigratorExample.MODID,
		name = ConfigMigratorExample.MODID, //default value for file name
		category = "general" 				//default value for main category
)
public class ExampleConfig {

	@Config.Ignore
	public static final String VERSION = Version.V2_0.getVersion();

	public enum Version {
		V1_0("1.0"), V1_1("1.1"), V2_0("2.0");
		final String version;
		Version(String version) { this.version = version; }
		public String getVersion() { return this.version; }
	}

	// 1.0: I:oldValue
	@Config.Comment(ExampleConfig.RENAMED_VALUE_COMMENT)
	@Config.Name(ExampleConfig.RENAMED_VALUE)
	public static int renamedValue = 1;
	static final String RENAMED_VALUE = "Renamed Value";
	@Config.Ignore public static final String RENAMED_VALUE_COMMENT = "Renamed value comment";

	// 1.0: list S:weightList with entries like "a=1"
	@Config.Comment("Test for a map created from string list")
	@Config.Name(ExampleConfig.WEIGHTS)
	public static Map<String, Integer> weights = new HashMap<>();
	static final String WEIGHTS = "Item Weights";

	// 1.0: list S:groupList with entries like "a, x, y"
	@Config.Comment("Test for a map of lists created from a stringlist")
	@Config.Name(ExampleConfig.GROUPS)
	public static Map<String, String[]> groups = new HashMap<>();
	static final String GROUPS = "Item Groups";

	// 1.0: B:toggleOn and B:toggleOff
	@Config.Comment("merged from toggleOn and toggleOff")
	@Config.Name(ExampleConfig.MERGED_OFF)
	public static boolean mergedOff = true;
	static final String MERGED_OFF = "Merged Off";

	// 1.0: B:toggleOn2 and B:toggleOn3
	@Config.Comment("merged from toggleOn2 and toggleOn3")
	@Config.Name(ExampleConfig.MERGED_ON)
	public static boolean mergedOn = false;
	static final String MERGED_ON = "Merged On";

	// 1.0: I:sumA, I:sumB, ...
	@Config.Comment("merged as sum from 4 ints")
	@Config.Name(ExampleConfig.MERGED_SUM)
	public static int mergedSum = 0;
	static final String MERGED_SUM = "Merged Sum";

	// 1.0: S:splitList=a; b;;c
	@Config.Comment("created by splitting a string")
	@Config.Name(ExampleConfig.SPLIT_LIST)
	public static String[] splitList = {};
	static final String SPLIT_LIST = "Split List";

	// 1.0: category general.oldsub
	@Config.Comment("re-ordered sub category")
	@Config.Name(ExampleConfig.SUBCAT)
	public static SubCategory subCategory = new SubCategory();
	static final String SUBCAT = "Sub Settings";
	static final String SUBCAT_PATH = "general." + SUBCAT;

	public static class SubCategory {

		@Config.Name("Flag")
		public boolean flag = false;

		// 1.0: general.movedOut, 1.1: general.movedIn, 2.0: sub settings.Moved In
		@Config.Comment("this value got renamed and moved from one subcat to another")
		@Config.Name(SubCategory.MOVED_IN)
		public String movedIn = "default";
		static final String MOVED_IN = "Moved In";

		// 1.0: general.batchInt
		@Config.Comment("this value got moved")
		@Config.Name(BATCH_INT)
		public int batchInt = 1;
		static final String BATCH_INT = "Batch Int";

		// 1.0: general.batchString
		@Config.Comment("this value got moved")
		@Config.Name(BATCH_STRING)
		public String batchString = "default";
		static final String BATCH_STRING = "Batch String";

	}

	/**
	 * Runs once on a config file with an older version, before Forge reads the values into the fields above.
	 * <p>
	 * The version blocks go from oldest to newest and all of them run for a file that is older than each of them. So
	 * every block works on the names the previous blocks left behind, which are the names the mod used at that
	 * version. A block written for 2.0 keeps working unchanged when 3.0 renames things again.
	 */
	public static void migrate(Configuration config, @Nullable ArtifactVersion fileVersion) {
		if (ConfigMigrator.isOlderThan(fileVersion, Version.V1_1.getVersion())) {
			// Rename values
			ConfigMigrator.renameProperty(config, "general", "oldValue", RENAMED_VALUE);
			ConfigMigrator.renameProperty(config, "general", "movedOut", "movedIn");

			// Remove old values
			ConfigMigrator.removeProperty(config, "general", "obsolete");
		}

		if (ConfigMigrator.isOlderThan(fileVersion, Version.V2_0.getVersion())) {
			// Move whole categories to a NEW name, would fail if new name already existed
			ConfigMigrator.moveCategory(config, "general.oldsub", SUBCAT_PATH);

			// Rename a value
			ConfigMigrator.renameProperty(config, SUBCAT_PATH, "flag", "Flag");

			// Move values somewhere else, won't create new ones
			ConfigMigrator.moveProperty(config, "general", "movedIn", SUBCAT_PATH, SubCategory.MOVED_IN);
			ConfigMigrator.moveProperty(config, "general", "batchInt", SUBCAT_PATH, SubCategory.BATCH_INT);
			ConfigMigrator.moveProperty(config, "general", "batchString", SUBCAT_PATH, SubCategory.BATCH_STRING);

			// 	Merge multiple old values into one new one
			// AND: Off if any of the old toggles was off
			ConfigMigrator.mergeProperties(config, "general", MERGED_OFF, true, Boolean::logicalAnd, "toggleOn", "toggleOff", "doesNotExist");
			ConfigMigrator.mergeProperties(config, "general", MERGED_ON, true, Boolean::logicalAnd, "toggleOn2", "toggleOn3");
			// SUM: only ints accepted, starting with 10
			ConfigMigrator.mergeProperties(config, "general", MERGED_SUM, 10, Integer::sum, "sumA", "sumB", "sumBroken", "sumWrongType");

			//	List operations
			// Split single String by ; to a String[] array
			ConfigMigrator.splitToList(config, "general", "splitList", ";");
			// and rename
			ConfigMigrator.renameProperty(config, "general", "splitList", SPLIT_LIST);

			// Turn String[] array to String, Integer map, by splitting by =
			ConfigMigrator.listToMap(config, "general", "weightList", "=", WEIGHTS);

			// Turn String[] array to String, String[]
			ConfigMigrator.listToMapOfArrays(config, "general", "groupList", ":", ",", GROUPS);
		}
	}

	/**
	 * Test setup: writes the file as version 1.0 would have, including some invalid entries.
	 */
	static void writeOldFile() throws IOException {
		TestingSuite.writeFile(ConfigMigratorExample.MODID, "~CONFIG_VERSION: " + Version.V1_0.getVersion(),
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
				"    S:obsolete=gone",
				"    S:weightList <",
				"        a=1",
				"        b = 2",
				"        broken",
				"     >",
				"    S:groupList <",
				"        a: x, y",
				"        b:z",
				"        a: w",
				"        ",
				"        brokenGroup",
				"     >",
				"    oldsub {",
				"        B:flag=true",
				"    }",
				"}");
	}

}
