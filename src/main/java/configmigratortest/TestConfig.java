package configmigratortest;

import java.util.HashMap;
import java.util.Map;

import net.minecraftforge.common.config.Config;

@Config(modid = ConfigMigratorTest.MODID)
public class TestConfig {

	@Config.Ignore
	public static final String VERSION = "2.0";

	@Config.Ignore
	public static final String RENAMED_VALUE_COMMENT = "Renamed value comment";

	@Config.Comment(RENAMED_VALUE_COMMENT)
	public static int renamedValue = 1;

	public static Map<String, Integer> weights = new HashMap<>();

	public static Map<String, String[]> groups = new HashMap<>();

	public static boolean mergedOff = true;

	public static boolean mergedOn = false;

	public static int mergedSum = 0;

	public static String[] splitList = {};

	public static Sub sub = new Sub();

	public static class Sub {

		public boolean flag = false;

		public String movedIn = "default";

		public int batchInt = 1;

		public String batchString = "default";

	}

}
