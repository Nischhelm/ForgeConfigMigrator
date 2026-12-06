package configmigratortest;

import net.minecraftforge.common.config.Config;

@Config(modid = ConfigMigratorTest.MODID, name = ConfigMigratorTest.VERSIONED_NAME)
public class TestVersionedConfig {

	public static int value = 1;

}
