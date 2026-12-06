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

## Helpers

All take dot-separated category paths. Category names are case-insensitive, property names case-sensitive (as in Forge).
Missing sources are skipped silently (methods return null). If the destination already exists, nothing happens, a
warning is logged and null is returned.

| Method | Purpose                                                                                                                                                                                                                   |
|---|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `getCategory` / `getProperty` | Lookup without creating anything (unlike `Configuration.getCategory`)                                                                                                                                                     |
| `getValue` | Value of a property, or a fallback if it doesn't exist                                                                                                                                                                    |
| `renameCategory`, `moveCategory`, `removeCategory` | Categories including their properties and sub-categories                                                                                                                                                                  |
| `renameProperty`, `moveProperty`, `moveProperties`, `removeProperty` | Properties                                                                                                                                                                                                                |
| `splitToList` | Single value like `a;b;c` becomes a list (String to String[] field)                                                                                                                                                       |
| `mergeProperties` | Several same-typed properties become one, folded from a start value with a merge function (e.g. toggles with `Boolean::logicalAnd`). Values are read by their type (`B:` Boolean, `I:` Integer, `D:` Double, else String) |
| `listToMap` | `String[]` of `key=value` entries become a `Map<String, ?>` field                                                                                                                                                         |
| `listToMapOfArrays` | `String[]` of `key, value, value, ...` entries become a `Map<String, String[]>` field                                                                                                                                     |
| `isOlderThan` | Version comparison (`DefaultArtifactVersion`)                                                                                                                                                                             |

`@Config` can't hold lists/sets, maps of maps or objects, or arrays of objects, so there are no helpers for those.

## Test mod

The `configmigratortest` package (not part of the helper) is a test mod that writes old config files on every launch,
migrates them and checks the results. Run it as runServer and look for `ConfigMigratorTest` in the log.

## Versioning and license

The version is in the comment at the top of `ConfigMigrator.java`. Minor versions add helpers, major versions break
existing ones.

Licensed under [MIT-0](LICENSE): copy, modify and relicense it freely, no attribution needed.

## Limitations

- FermiumBooter's `@MixinConfig.ConfigToggle` reads the `.cfg` during the coremod phase, before the mod is
  constructed. So renaming/moving mixin toggles will misread them as their defaultEnabled on the launch they are migrated.