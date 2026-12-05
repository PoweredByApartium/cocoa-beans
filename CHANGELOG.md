# CHANGELOG

## 0.0.54
- [commands] Add named arguments: `NamedArgument`, `FlagArgument` (`-l` / `--loud`) and `OptionArgument<T>` (`-v 10` / `--volume 10`) with `NamedArgument#flag` and `NamedArgument#option()` builder
- [commands] `OptionArgument` can refer to its parser by keyword, `NamedArgument.option().parser("keyword")`
- [commands] Add `ResolvableArgumentParser` and `ResolutionContext`, for parsers that are resolved when they are registered
- [commands] Add `NamedArgumentParser` and `InvalidNamedArgumentResponse`
- [commands] Read named arguments from `CommandContext#flag`, `CommandContext#option`, `CommandContext#flags` and `CommandContext#options`
- [commands] Add `@IncludeInParser` and `IncludableParser`, include fields and methods without parameters in a parser by group name, from a class, its super classes or the command manager
- [commands] `@IncludeInParser` supports collections, every element is included in the group's parser
- [commands] Non-public methods are now scanned for parser annotations
- [commands] Add `EmptyInputCapableParser` for parsers that may succeed without consuming input
- [commands] Add `UnionCappableParser` to merge parsers with the same keyword, and union tokens in the command lexer
- [commands] Add `ParserScan`, `ParserSite`, `ParserLayers`, `ParserLayer` and `LayeredParser`, parsers are now registered in layers (command manager, class, method) so a factory can see and extend a parser from a wider layer
- [commands] 💥 **Breaking** `ParserFactory#getArgumentParser(GenericNode, Annotation, GenericDeclaration)` is now `getArgumentParser(ParserSite, ParserScan)`, factories need to know the layers and which element (class, method, field) was annotated, and register parsers into the scan instead of returning a map
- [commands] Update all built-in `ParserFactory` implementations (`WithParserFactory`, `SourceParserFactory`, `IntRangeParserFactory`, `ParserProviderFactory` and `IncludeInParserFactory`) to the new `getArgumentParser(ParserSite, ParserScan)` signature, custom `ParserFactory` implementations need to be updated the same way
- [commands] 💥 **Breaking** `ParserFactory#findClassParsers` and `ParserFactory#getArgumentParsers` no longer return a map, use `ParserFactory#registerParsers` / `registerAnnotationParsers` with a `ParserScan`, so a parser can build on one registered earlier
- [commands] 💥 **Breaking** `CommandContext` is now an interface instead of a record (`new CommandContext(...)` is gone, `CommandContextImpl` is internal), so named argument accessors can be added without exposing the internal state
- [commands] 💥 **Breaking** `CommandContext#error()` returns `Optional<BadCommandResponse>` instead of a nullable value, to make the missing error explicit
- [common] Add 26.3 to MinecraftVersion
- [common] Add `OptionalFloat#ifPresentOrElse`
- [repo] Upgrade to Gradle 9.7.1

## 0.0.53
- [state] Add `ListObservable#set` for replacing an element by index
- [build] Gradle dependency verification
- [repo] Fixes for Writerside versions list
- [common] Add 26.2 to MinecraftVersion
- [schematic] Fix incorrect schematic size calculation across multiple chunk branches
- [schematic] Fix block index serialization relying on `BlockData` object identity
- [schematic] Fix preferred block and index encoders not being registered for decoding
- [schematic] Preserve body extensions when creating and rebuilding schematics
- [schematic] Fix negative shifts silently dropping blocks
- [schematic] Fix chunk bounds validation for negative coordinates
- [schematic] Prevent BlockChunk#getPointers from exposing internal pointer storage
- [schematic] Fix rotation normalization for negative and overflowing rotations
- [schematic] Fix block iterators returning `null` instead of throwing `NoSuchElementException` when exhausted
- [schematic-spigot] Fix legacy sign capture and placement using incompatible sign line representations

## 0.0.52
- [state] Add `WatcherOperator#attach` to allow re-attaching a detached watcher to a new operator

## 0.0.51
- [commands] Add prioritization for tab completions
- [commands] Keywords will now be prioritized in tab completion
- [common] Override MinecraftVersion#toString
- [common] Add MinecraftVersion#getByProtocolVersion
- [common] Add 26.1.x to MinecraftVersion

## 0.0.50
- [commands] Improve ArgumentMapper injection
- [commands] Add HelpMenu
- [common] Add ClassLoaderUtils
- [common] Add MapClassLoader
- [spigot] Optimized Visibility API internals to reduce unnecessary hide/show player calls
- [state] Add `ListObservable#sorted` for live per-element observable-key ordering with stable sort and an already-sorted short-circuit
- [state] Add `CollectionObservable#as(...)` with collectors for converting observable collections to `SetObservable`&`ListObservable`
- [state] Ensure `CollectionObservable#filter` returns results in a consistent order
- [state] Add `CollectionObservable#flatMapEach` for live per-element mapping to inner observables.
- [state] Add `CollectionObservable#mapEach` for live per-element transformation of observable collections.
- [spigot] Fix `VisibilityPlayer` returning stale refs during quit/rejoin by introducing `onQuit()`/`onJoin()` lifecycle methods
- [spigot] Fix `SpigotViewerGroup` leaking disconnected `Player` references by using a `WeakHashMap`-backed observable set
- [state] Fix `SetObservable` always using `Set::copyOf`, add `copyOf` and `createInitSet` factory overloads
- [state] Add `QueueObservable`
- [state] Add `Observable#linkedList`

## 0.0.49
- [state] Improve type flexibility of `Observable.compound`
- [commands-spigot] Add `WorldTypeParser`
- [commands] Add CommandDocs annotations
- [commands-spigot] Make `WorldParser` use `NoSuchWorldResponse` for missing worlds
- [commands] Allow overriding `ContextualMapBasedParser` no-such-element response
- [state] Define flatMap behavior for null source values
- [common] Add BoxSurfaceIterator

## 0.0.48
- [spigot] Fix player quit handling in `VisibilityListener`

## 0.0.47
- [repo] Require CHANGELOG entry for each PR (can be skipped with a label)
- [commands] Add DurationParser
- [commands] Fix CompoundParser tab completion with multiple arguments
- [commands] Add multiple arguments tab completion support to ArgumentParser
- [state] Add `Observable#flatMap` for flattening observables

## 0.0.46
- [schematic] Introduce schematic API
- [state] Add `CollectionObservable#filter(Function<E, Observable<Boolean>>)` for live filtered collection views
- [scoreboard] Fixes identity issue with internal stuff
- [scoreboard-spigot] Add support for minecraft 1.21.6
- [common] Bump Minecraft versions from 1.21.6 to 1.21.11
- [common] Make MinecraftVersion comparable
- [repo] Remove all references to the old nexus instance

## 0.0.45
- [common] Add DNSLookup

## 0.0.44
- [commands] Add ArgumentConverter

## 0.0.43
- [repo] Add `cocoa-beans-` prefix to bom artifact
- [repo] Project restructure

## 0.0.42
- [repo] Add `cocoa-beans-` prefix to all artifact ids
- [repo] Publish gradle module metadata

## 0.0.41
- [cicd] The maven groupId of the project is now `dev.apartium.cocoa-beans`
- [cicd] Publishing to maven central
- [cicd] Rename `platform` module to `bom`
- [scoreboard] Add numeric & team display
- [scoreboard] Add ViewerGroup
- [state] Add LazyWatcher
- [scoreboard] Add TabList api
- [commands] Add Virtual commands fallback parser

## 0.0.40
- [spigot] Add NMSUtils
- [common] Add Ensures#isFalse
- [repo] Add platform maven artifact
- [commands] Make PluginParser case insensitive

## 0.0.39
- [commands-spigot] Add `PluginParser`
- [commands-spigot] Add `WorldParser` to SpigotParsers
- [commands-spigot] Fix `WorldParser` to support on legacy versions
- [common] Bump Minecraft Version 1.21.2 - 1.21.5
- [commands] Add Contextual Report for "Not Found" Results in `MapBasedParser` as `NoSuchElementInMapResponse`
- [common] 📺 **Observable** api
- [commands] Add ContextualMapBasedParser
- [commands] Add `VirtualCommand`
- [minecraft] Add minecraft module
- [scoreboard] Add Scoreboard api for Spigot & Minestom
- [animation] Add Animation state

## 0.0.38
- [commands] Add `WrappedArgumentParser` for better handling of argument parsers
- [commands-spigot] Improve `LocationParser` that will use `CompoundParser`
- [commands-spigot] Add `WorldParser`
- [commands] Fixes CompoundParser method access modifiers
- [commands] Fixes MapBasedParser tabCompletion index
- [commands] Added error logging for cases where subcommand methods are non-public or when variables are misused.
- [commands] Added `MethodUtils#getAllMethods(Class)` for getting all methods of a class including inherited & public & non-public
- [commands] Fixes bug with `ExecptionHandle` ignoring value
- [commands] Removed `ExecptionArgumentMapper` in favor of `ArgumentMapper`
- [commands] Added additional types to `ArgumentMapper#mapIndices`
- [commands] Added External Requirement Factory: Allows custom factories to override annotation behavior, enabling requirements from external sources. `CommandManager#registerRequirementFactory`
- [commands] Added `EvaluationContext`
  
## 0.0.37
- [commands] Enhanced command handling with improved serialization of subcommands
- [commands] Introduced a new CommandLexer interface for better command tokenization
- [commands] Added infrastructure for parameter names in argument parsers, for future improving clarity
- [commands] Updated exception handling in command tests for more precise error reporting
- [spigot] Change EnchantGlow's key and name so it wouldn't collide with other plugins
- [commands] Add support for named command arguments
- [common] Add `CollectionHelpers#mergeInto(Map<K, V>, Map<K, V>)` to add all elements from one map to another if key isn't present
- [commands] Improve code structure for registering a command
- [commands] Add Compound parser
- [commands] Add `ParserAssertions#assertParserTabCompletion` for better unit testing

## 0.0.36
- [common] Improve MinecraftVersion added known version (1.8 to 1.21.1) with protocol number and some helper methods
- [commands] Add UUIDParser
- [commands] Add GameMode parser with lazy mapping
- [spigot] Fix getting protocol version before checking if server version is known
- [spigot] Add simple dependency injection capabilities to ListenerAutoRegistration
- [commands] Add ParserAssertions class for parser testing
- [commands-spigot] Add GameModeParser to `SpigotCommandManager.SPIGOT_PARSERS`
- [commands] WithParser support keyword change
- [commands] Add new constructor to every `ArgumentParser` with those two arguments `int, String`
- [commands] Add QuotedStringParser & ParagraphParser
- [commands] Improve ObjectMapper performance by pre-calculating parsers during initialization instead of at runtime

## 0.0.35
- [spigot] **hotfix** Wrong package for `PlayerVisibilityController_1_8_R1`
- [spigot] **hotfix** Hidden groups don't always update (Added test to make sure it doesn't happen again)
- [spigot] **hotfix** Fixes reload when leave all groups
- [spigot-commands] Fixes the bug of sender type invert didn't work at new version

## 0.0.32
- [commands] Add lazy map for map based parser
- [commands] Add `CommandProcessingContext#report`
- [commands] Add additional CommandInfo as such `Description` & `Usage` & `LongDescription`
- [commands] Fixes duplication of tab completion options
- [commands] Add ignore case for map based parser
- [commands] Add dynamic parser for method/class
- [common] Add Rotation and Transform classes
- [docs] Add docs talking about region box, transform, region and rotation.
- [spigot-commands] `MaterialParser` using namespaced key for tab competition
- [spigot] Fix visibility API to work on 1.8
- [commands] Add `ValueRequirement`
- [docs] Add docs about region box, transform, region and rotation.

## v0.0.29
- [commands] Improve location parser
- [common]  Add DummyCollection & DummyList
- [commands] optional or invalid arguments
- [spigot] visibility manager api
- [commands] Polymorphic command declaration
- Introduce new docs based on Writerside
