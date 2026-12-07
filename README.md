# ConfigMigrator

A single source file (`src/main/java/configmigrator/ConfigMigrator.java`) to copy into 1.12.2 mods. 
It migrates Forge `Configuration` (`.cfg`) files, similar to BetterConfig's `@BetterConfig.AfterRead` + `ConfigMigrationHelper`.

Copy it into your mod's own package (e.g. `mymod.config`), so different mods
shipping different versions of it don't clash.

## How it works

The config version is stored in the file using Forge's own `~CONFIG_VERSION: <version>` marker. On load, if the
version in the file differs from the current one, your migration runs on the freshly read `Configuration` before
any values are used. The file is written with the new version on the next save, after the values were read.

New files get the current version and are not migrated.

## How to implement

How it's implemented depends whether you use the new `@Config` system or the old manual `Configuration` one:

### 1. `@Config` annotated configs

Call `migrateAnnotationConfig` from the constructor or static initializer of the `@Mod` class. Forge loads
`@Config` classes right after constructing the mod, so this is the last moment before the values are read.
The helper hands its `Configuration` to Forge's `ConfigManager`, so Forge keeps writing the version marker.

```java
//in main mod class
@Mod(modid = MyMod.MODID, ...)
public class MyMod {
	public MyMod() {
		ConfigMigrator.migrateAnnotationConfig(CFG_NAME, CFG_VERSION, MyModConfig::migrate);
	}
}
```
```java
// in mod config class
@Config(name = CFG_NAME, ...)
public class MyModConfig {
    public static void migrate(Configuration config, @Nullable ArtifactVersion fileVersion) {
        if (ConfigMigrator.isOlderThan(fileVersion, "1.1.0")) {
            ConfigMigrator.renameProperty(config, "general.server settings", "Old Name", "New Name");
        }
        if (ConfigMigrator.isOlderThan(fileVersion, "2.0.0")) {
            ConfigMigrator.moveCategory(config, "general.misc", "general.server settings.misc");
            ConfigMigrator.listToMap(config, "general", "Item Weights", "=", "Item Weight Map");
        }
    }
}
```

`fileVersion` is null if the file has no version marker, e.g. because it was created before versioning was added.
`isOlderThan` treats null as older than everything.

Note that (sub-)category names get automatically lowercased by forge, which includes Map config entries.

#### Only writing a version

To give a `@Config` file a version without migrating anything (e.g. to start versioning before the first migration
is needed), call `ConfigMigrator.setAnnotationConfigVersion(configName, version)`. Unlike `migrateAnnotationConfig`
it also works after Forge loaded the config (e.g. in preInit); it then sets the version on Forge's `Configuration`
via reflection and saves the file. `setVersion(Configuration, version)` does the same for any `Configuration`.

### 2. Manual `Configuration`

Use `loadAndMigrate` instead of `new Configuration(file)` to create your config object. 
It doesn't autosave its changes, so you still have to `config.save()` when you're done, as usual.
You can detect the migration like other changes with `config.hasChanged()`.

```java
Configuration myCfg = ConfigMigrator.loadAndMigrate(file, CFG_VERSION, MyModConfig::migrate);
```

## Methods

All take dot-separated category paths. Category names are case-insensitive, property names case-sensitive.
Missing sources are skipped silently (methods return null). If the destination already exists, nothing happens, a
warning is logged and null is returned.

Usually you will rename, move or remove categories and properties via
- `renameCategory`, `moveCategory`, `removeCategory`
- `renameProperty`, `moveProperty`, `moveProperties`, `removeProperty`

To deal with changing types of configs, the following methods are available

| Method | Purpose                                                                                   |
|---|-------------------------------------------------------------------------------------------|
| `mergeProperties` | Several same-typed properties become one, folded from a start value with a merge function. |
| `splitToList` | String like `a;b;c` becomes a String[] array                                        |
| `listToMap` | String[] array of `key=value` entries becomes a `Map<String, ?>` field                    |
| `listToMapOfArrays` | String[] array of `key: value, value, ...` entries becomes a `Map<String, String[]>` field |

Further methods:

| Method | Purpose                                                                                                                                                                                                                   |
|---|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `getCategory` / `getProperty` | Lookup without creating anything                                                                                                                                                                                          |
| `getValue` | Value of a property, or a fallback if it doesn't exist                                                                                                                                                                    |
| `isOlderThan` | Version comparison (`DefaultArtifactVersion`)                                                                                                                                                                             |

Forge configs can't hold maps of maps or objects, or arrays of objects, so there are no helpers for those.

## Example mod

The `configmigratorexample` package (not part of the helper) is an example and test mod. `ExampleConfig` shows a
typical `@Config` migration with version blocks. On every launch the mod writes config files of an older version,
migrates them and checks the results. Run it as runServer and look for `ConfigMigratorExample` in the log.

## Versioning and license

The version is in the comment at the top of `ConfigMigrator.java`. Minor versions add helpers, major versions break
existing ones.

Licensed under [MIT-0](LICENSE): copy, modify and relicense it freely, no attribution needed.

## Limitations

- FermiumBooter's `@MixinConfig` reads the `.cfg` during the coremod phase, before the mod is
  constructed. So renaming/moving mixin toggles will misread them as their defaultEnabled on the launch they are migrated.