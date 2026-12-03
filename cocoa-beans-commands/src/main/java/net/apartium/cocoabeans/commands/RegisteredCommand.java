/*
 * Copyright 2024 Apartium
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */

package net.apartium.cocoabeans.commands;

import net.apartium.cocoabeans.CollectionHelpers;
import net.apartium.cocoabeans.Dispensers;
import net.apartium.cocoabeans.commands.exception.ExceptionHandle;
import net.apartium.cocoabeans.commands.exception.HandleExceptionVariant;
import net.apartium.cocoabeans.commands.exception.UnknownTokenException;
import net.apartium.cocoabeans.commands.lexer.ArgumentParserToken;
import net.apartium.cocoabeans.commands.lexer.CommandToken;
import net.apartium.cocoabeans.commands.lexer.KeywordToken;
import net.apartium.cocoabeans.commands.lexer.UnionArgumentParserToken;
import net.apartium.cocoabeans.commands.parsers.ArgumentParser;
import net.apartium.cocoabeans.commands.parsers.ParserFactory;
import net.apartium.cocoabeans.commands.parsers.ParserLayer;
import net.apartium.cocoabeans.commands.parsers.ParserScan;
import net.apartium.cocoabeans.commands.requirements.Requirement;
import net.apartium.cocoabeans.commands.requirements.RequirementEvaluationContext;
import net.apartium.cocoabeans.commands.requirements.RequirementFactory;
import net.apartium.cocoabeans.commands.requirements.RequirementSet;
import net.apartium.cocoabeans.commands.virtual.VirtualCommandDefinition;
import net.apartium.cocoabeans.commands.virtual.VirtualCommandVariant;
import net.apartium.cocoabeans.reflect.ClassUtils;
import net.apartium.cocoabeans.reflect.MethodUtils;
import net.apartium.cocoabeans.structs.Entry;

import java.lang.annotation.Annotation;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Stream;

import static net.apartium.cocoabeans.commands.RegisteredVariant.REGISTERED_VARIANT_COMPARATOR;

/*package-private*/ class RegisteredCommand {

    private static final Comparator<HandleExceptionVariant> HANDLE_EXCEPTION_VARIANT_COMPARATOR = (a, b) -> Integer.compare(b.priority(), a.priority());

    public record RegisteredCommandNode(CommandNode listener, RequirementSet requirements) {}
    public record VirtualCommandNode(VirtualCommandDefinition command, Function<CommandContext, Boolean> callback) {}

    private final CommandManager commandManager;

    private final List<RegisteredCommandNode> commands = new ArrayList<>();
    private final List<VirtualCommandNode> virtualNodes = new ArrayList<>();

    private final List<HandleExceptionVariant> handleExceptionVariants = new ArrayList<>();
    private final CommandBranchProcessor commandBranchProcessor;
    private CommandInfo commandInfo = new CommandInfo(List.of(), List.of(), List.of());

    private final String label;
    private final List<String> aliases = new ArrayList<>();

    RegisteredCommand(CommandManager commandManager, String label) {
        this.commandManager = commandManager;

        commandBranchProcessor = new CommandBranchProcessor(commandManager);
        this.label = label;
    }

    private void addAliases(Class<?> clazz) {
        Command command = clazz.getAnnotation(Command.class);
        if (command == null)
            return;

        aliases.addAll(Arrays.asList(command.aliases()));
        aliases.remove(label);
    }

    public void addNode(CommandNode node) {
        Class<?> clazz = node.getClass();

        addAliases(clazz);

        commandInfo = commandInfo.merge(CommandInfo.createFromAnnotations(List.<Annotation[]>of(clazz.getAnnotations())));

        RequirementSet requirementSet = new RequirementSet(findAllRequirements(node, clazz));

        Method fallbackHandle;
        try {
            fallbackHandle = clazz.getMethod("fallbackHandle", Sender.class, String.class, String[].class);
        } catch (Exception e) {
            throw new RuntimeException("What is going on here", e);
        }

        this.commands.add(new RegisteredCommandNode(
                node,
                new RequirementSet(
                        requirementSet,
                        RequirementFactory.createRequirementSet(node, fallbackHandle.getAnnotations(), commandManager.requirementFactories, commandManager.getExternalRequirementFactories())
                ))
        );
        Map<String, ArgumentParser<?>> classParsers = new HashMap<>();
        MethodHandles.Lookup publicLookup = MethodHandles.publicLookup();

        // Add class parsers & class parsers
        ParserScanImpl classScan = new ParserScanImpl(
                node,
                ParserLayer.CLASS,
                ParserScanImpl.layers(
                        ParserScanImpl.layer(ParserLayer.CLASS, classParsers),
                        ParserScanImpl.layer(ParserLayer.MANAGER, commandManager.argumentTypeHandlerMap)
                )
        );
        ParserFactory.findClassParsers(classScan, clazz, commandManager.parserFactories);
        classScan.resolveParsers();

        // Add command manager argument parsers
        Map<String, ArgumentParser<?>> argumentTypeHandlerMap = new HashMap<>(classParsers);
        CollectionHelpers.mergeInto(
                argumentTypeHandlerMap,
                commandManager.argumentTypeHandlerMap
        );

        List<Requirement> classRequirementsResult = new ArrayList<>();
        CommandOption commandOption = createCommandOption(requirementSet, commandBranchProcessor, classRequirementsResult);

        Map<CommandOption, Set<AnnotatedElement>> dirtyCommands = new IdentityHashMap<>();

        for (Method method : MethodUtils.getAllMethods(clazz)) {
            SubCommand[] subCommands = method.getAnnotationsByType(SubCommand.class);

            for (SubCommand subCommand : subCommands) {
                dirtyCommands.computeIfAbsent(commandOption, key -> new HashSet<>()).add(method);
                try {
                    parseSubCommand(
                            new ParserSubCommandContext(
                                    method,
                                    subCommand,
                                    clazz,
                                    node,
                                    commandOption,
                                    classParsers,
                                    argumentTypeHandlerMap,
                                    requirementSet
                            ),
                            publicLookup,
                            new ArrayList<>(),
                            new ArrayList<>(classRequirementsResult),
                            dirtyCommands
                    );
                } catch (IllegalAccessException e) {
                    Dispensers.dispense(e);
                    return;
                }
            }

            try {
                serializeExceptionHandles(method, node, publicLookup);
            } catch (IllegalAccessException e) {
                Dispensers.dispense(e);
                return;
            }

            Set<Method> methods = MethodUtils.getMethodsFromSuperClassAndInterface(method);
            for (Method targetMethod : methods) {
                try {
                    handleSubCommand(
                            new ParserSubCommandContext(
                                    method,
                                    null,
                                    clazz,
                                    node,
                                    commandOption,
                                    classParsers,
                                    argumentTypeHandlerMap,
                                    requirementSet
                            ),
                            publicLookup,
                            targetMethod,
                            classRequirementsResult,
                            dirtyCommands
                    );
                } catch (IllegalAccessException e) {
                    Dispensers.dispense(e);
                    return;
                }
            }

        }

        commandInfo = commandManager.mappingCommandInfo(
                commandInfo,
                commands.stream()
                        .map(RegisteredCommandNode::listener)
                        .map(Object::getClass)
                        .map(AnnotatedElement.class::cast)
                        .toList()
        );

        dirtyCommands.forEach((option, annotations) ->
                option.setCommandInfo(commandManager.mappingCommandInfo(option.getCommandInfo(), annotations))
        );
    }

    private RequirementSet getVirtualRequirement(Map<String, Object> metadata) {
        Set<Requirement> requirements = new HashSet<>();

        for (Function<Map<String, Object>, Set<Requirement>> metadataHandler : commandManager.getMetadataHandlers()) {
            Set<Requirement> apply = metadataHandler.apply(metadata);
            if (apply != null)
                requirements.addAll(apply);
        }

        return new RequirementSet(requirements);
    }

    public void addVirtualCommand(VirtualCommandDefinition virtualCommandDefinition, Function<CommandContext, Boolean> callback, ArgumentParser<?> fallbackParser) {
        commandInfo = commandInfo.merge(virtualCommandDefinition.info());

        this.virtualNodes.add(new VirtualCommandNode(virtualCommandDefinition, callback));

        List<Requirement> classRequirementsResult = new ArrayList<>();
        CommandOption virtualOption = createCommandOption(
                getVirtualRequirement(virtualCommandDefinition.metadata()),
                this.commandBranchProcessor,
                classRequirementsResult
        );

        List<RegisterArgumentParser<?>> parsersResult = new ArrayList<>();
        for (VirtualCommandVariant variant : virtualCommandDefinition.variants()) {
            List<CommandToken> tokens = commandManager.getCommandLexer().tokenize(variant.variant());

            CommandOption currentOption = virtualOption;
            RequirementSet methodRequirements = getVirtualRequirement(variant.metadata());

            for (int i = 0; i < tokens.size(); i++) {
                CommandToken token = tokens.get(i);

                if (token instanceof KeywordToken keywordToken) {
                    currentOption = createKeywordOption(
                            currentOption,
                            variant.ignoreCase(),
                            keywordToken,
                            resolveRequirementsForBranch(i, methodRequirements),
                            classRequirementsResult
                    );
                    continue;
                }

                if (token instanceof ArgumentParserToken argumentParserToken) {
                    currentOption = createArgumentOption(
                            currentOption,
                            argumentParserToken,
                            commandManager.argumentTypeHandlerMap,
                            resolveRequirementsForBranch(i, methodRequirements),
                            parsersResult,
                            classRequirementsResult,
                            fallbackParser
                    );
                    continue;
                }

                if (token instanceof UnionArgumentParserToken unionArgumentParserToken) {
                    currentOption = createArgumentOption(
                            currentOption,
                            unionArgumentParserToken,
                            commandManager.argumentTypeHandlerMap,
                            resolveRequirementsForBranch(i, methodRequirements),
                            parsersResult,
                            classRequirementsResult,
                            fallbackParser
                    );
                    continue;
                }

                throw new UnknownTokenException(token);
            }
        }
    }

    private void serializeExceptionHandles(Method method, CommandNode node, MethodHandles.Lookup publicLookup) throws IllegalAccessException {
        for (Method targetMethod : Stream.concat(
                Stream.of(method),
                MethodUtils.getMethodsFromSuperClassAndInterface(method).stream()
        ).toList()) {
            ExceptionHandle exceptionHandle = targetMethod.getAnnotation(ExceptionHandle.class);
            if (exceptionHandle == null)
                continue;

            if (!Modifier.isPublic(method.getModifiers()))
                throw new IllegalAccessException("Method " + method.getName() + "#" + node.getClass().getSimpleName() + " is not public");

            CollectionHelpers.addElementSorted(
                    handleExceptionVariants,
                    getHandleExceptionVariant(node, method, exceptionHandle, publicLookup),
                    HANDLE_EXCEPTION_VARIANT_COMPARATOR
            );
        }

    }

    private HandleExceptionVariant getHandleExceptionVariant(GenericNode node, Method method, ExceptionHandle exceptionHandle, MethodHandles.Lookup publicLookup) {
        RegisteredVariant.Parameter[] parameters = RegisteredVariant.Parameter.of(node, method.getParameters(), commandManager.argumentRequirementFactories);

        try {
            return new HandleExceptionVariant(
                    exceptionHandle.value(),
                    publicLookup.unreflect(method),
                    Arrays.stream(method.getParameters()).map(Parameter::getType).toArray(Class[]::new),
                    node,
                    commandManager.getArgumentMapper().mapIndices(
                            parameters,
                            List.of(),
                            List.of(),
                            Map.of(
                                    exceptionHandle.value(), List.of(
                                            context -> context.parsedArgs().entrySet()
                                                    .stream()
                                                    .filter(entry -> exceptionHandle.value().isAssignableFrom(entry.getKey()))
                                                    .map(Map.Entry::getValue)
                                                    .filter(list -> !list.isEmpty())
                                                    .findFirst()
                                                    .map(list -> list.get(0))
                                                    .orElse(null)
                                    )
                            )
                    ),
                    exceptionHandle.priority()
            );
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    private void handleSubCommand(ParserSubCommandContext context, MethodHandles.Lookup publicLookup, Method targetMethod, List<Requirement> classRequirementsResult, Map<CommandOption, Set<AnnotatedElement>> dirtyCommands) throws IllegalAccessException {
        ExceptionHandle exceptionHandle;
        if (targetMethod == null)
            return;

        SubCommand[] superSubCommands = targetMethod.getAnnotationsByType(SubCommand.class);

        for (SubCommand subCommand : superSubCommands) {
            parseSubCommand(new ParserSubCommandContext(context.method, subCommand, context.clazz, context.commandNode, context.commandOption, context.classParsers, context.argumentTypeHandlerMap, context.requirementSet), publicLookup, new ArrayList<>(), new ArrayList<>(classRequirementsResult), dirtyCommands);
        }

        exceptionHandle = targetMethod.getAnnotation(ExceptionHandle.class);
        if (exceptionHandle != null) {
            CollectionHelpers.addElementSorted(
                    handleExceptionVariants,
                    getHandleExceptionVariant(context.commandNode, context.method, exceptionHandle, publicLookup),
                    HANDLE_EXCEPTION_VARIANT_COMPARATOR
            );
        }
    }

    private HelpMenu generateHelpMenu(ArgumentContext context) {
        RequirementEvaluationContext requirementContext = new RequirementEvaluationContext(
                context.sender(),
                context.commandName(),
                context.args(),
                0
        );

        List<Entry<RequirementSet, CommandOption>> entryList = commandBranchProcessor.objectMap.stream()
                .filter(entry -> entry.key().meetsRequirements(requirementContext).meetRequirement())
                .toList();

        if (entryList.isEmpty())
            return null;

        return new HelpMenu(
                label,
                aliases,
                commandInfo,
                entryList.get(0).key(),
                entryList.stream()
                        .flatMap(entry -> this.generateHelpMenuEntries(requirementContext, entry.value()).stream())
                        .toList()
        );
    }

    private List<HelpMenuEntry> generateHelpMenuEntries(RequirementEvaluationContext requirementContext, CommandOption commandOption) {
        return commandOption.generateHelpMenuEntries(Set.of(), "", requirementContext);
    }

    private void parseSubCommand(ParserSubCommandContext context, MethodHandles.Lookup publicLookup, List<RegisterArgumentParser<?>> parsersResult, List<Requirement> requirementsResult, Map<CommandOption, Set<AnnotatedElement>> dirtyCommands) throws IllegalAccessException {
        if (context.subCommand == null)
            return;

        if (!Modifier.isPublic(context.method.getModifiers()))
            throw new IllegalAccessException("Method " + context.clazz.getName() + "#" + context.method.getName() + " is not public");

        if (Modifier.isStatic(context.method.getModifiers()))
            throw new IllegalAccessException("Static method " + context.clazz.getName() + "#" + context.method.getName() + " is not supported");


        Map<String, ArgumentParser<?>> methodArgumentTypeHandlerMap = new HashMap<>();

        ParserScanImpl parserScan = new ParserScanImpl(
                context.commandNode,
                ParserLayer.METHOD,
                ParserScanImpl.layers(
                        ParserScanImpl.layer(ParserLayer.METHOD, methodArgumentTypeHandlerMap),
                        ParserScanImpl.layer(ParserLayer.CLASS, context.classParsers),
                        ParserScanImpl.layer(ParserLayer.MANAGER, commandManager.argumentTypeHandlerMap)
                )
        );

        // Super methods first, the method itself lasts, so it takes precedence (last registration wins)
        for (Method targetMethod : MethodUtils.getMethodsFromSuperClassAndInterface(context.method))
            ParserFactory.registerParsers(parserScan, targetMethod, false, commandManager.parserFactories);

        ParserFactory.registerParsers(parserScan, context.method, false, commandManager.parserFactories);
        parserScan.resolveParsers();

        CollectionHelpers.mergeInto(
                methodArgumentTypeHandlerMap,
                context.argumentTypeHandlerMap
        );

        CommandInfo methodInfo = generateCommandInfo(context.method);

        RequirementSet methodRequirements = new RequirementSet(
                findAllRequirements(context.commandNode, context.method),
                context.requirementSet
        );


        String[] split = context.subCommand.value().split("\\s+");
        if (isEmptyArgs(split)) {
            CommandOption cmdOption = createCommandOption(methodRequirements, commandBranchProcessor, requirementsResult);
            dirtyCommands.computeIfAbsent(cmdOption, key -> new HashSet<>()).add(context.method);

            cmdOption.setCommandInfo(cmdOption.getCommandInfo().merge(methodInfo));
            RegisteredVariant.Parameter[] parameters = RegisteredVariant.Parameter.of(context.commandNode, context.method.getParameters(), commandManager.argumentRequirementFactories);

            try {
                addSubCommand(context, publicLookup, parsersResult, requirementsResult, cmdOption, parameters);
            } catch (IllegalAccessException e) {
                throw new RuntimeException("Error accessing method", e);
            } catch (NoSuchElementException e) {
                throw new NoSuchElementException("There is an misused parameter for the following method " + context.clazz.getName() + "#" + context.method.getName() + "\nSub command value: " + context.subCommand.value(), e);
            }

            return;
        }

        CommandOption currentCommandOption = context.commandOption;
        dirtyCommands.computeIfAbsent(currentCommandOption, key -> new HashSet<>()).add(context.method);

        List<CommandToken> tokens = commandManager.getCommandLexer().tokenize(context.subCommand.value());

        for (int i = 0; i < tokens.size(); i++) {
            CommandToken token = tokens.get(i);
            RequirementSet requirements = resolveRequirementsForBranch(i, methodRequirements);

            if (token instanceof KeywordToken keywordToken) {
                currentCommandOption = createKeywordOption(currentCommandOption, context.subCommand.ignoreCase(), keywordToken, requirements, requirementsResult);
                dirtyCommands.computeIfAbsent(currentCommandOption, key -> new HashSet<>()).add(context.method);
                continue;
            }

            if (token instanceof ArgumentParserToken argumentParserToken) {
                currentCommandOption = createArgumentOption(currentCommandOption, argumentParserToken, methodArgumentTypeHandlerMap, requirements, parsersResult, requirementsResult, null);
                dirtyCommands.computeIfAbsent(currentCommandOption, key -> new HashSet<>()).add(context.method);
                continue;
            }

            if (token instanceof UnionArgumentParserToken unionArgumentParserToken) {
                currentCommandOption = createArgumentOption(currentCommandOption, unionArgumentParserToken, methodArgumentTypeHandlerMap, requirements, parsersResult, requirementsResult, null);
                continue;
            }

            throw new UnknownTokenException(token);
        }


        currentCommandOption.setCommandInfo(currentCommandOption.getCommandInfo().merge(methodInfo));

        RegisteredVariant.Parameter[] parameters = RegisteredVariant.Parameter.of(context.commandNode, context.method.getParameters(), commandManager.argumentRequirementFactories);

        try {
            addSubCommand(context, publicLookup, parsersResult, requirementsResult, currentCommandOption, parameters);
        } catch (NoSuchElementException e) {
            throw new NoSuchElementException("There is an misused parameter for the following method " + context.clazz.getName() + "#" + context.method.getName() + "\nSub command value: " + context.subCommand.value(), e);
        }
    }

    private void addSubCommand(ParserSubCommandContext context, MethodHandles.Lookup publicLookup, List<RegisterArgumentParser<?>> parsersResult, List<Requirement> requirementsResult, CommandOption currentCommandOption, RegisteredVariant.Parameter[] parameters) throws IllegalAccessException {
        CollectionHelpers.addElementSorted(
                currentCommandOption.getRegisteredCommandVariants(),
                new RegisteredVariant(
                        publicLookup.unreflect(context.method),
                        parameters,
                        context.commandNode,
                        commandManager.getArgumentMapper().mapIndices(
                                parameters,
                                parsersResult,
                                requirementsResult,
                                Map.of(HelpMenu.class, List.of(this::generateHelpMenu))
                        ),
                        context.subCommand.priority(),
                        Optional.ofNullable(context.method.getAnnotation(CommandDocs.Section.class)).map(CommandDocs.Section::value).orElse(null),
                        Optional.ofNullable(context.method.getAnnotation(CommandDocs.Hidden.class)).isPresent(),
                        Optional.ofNullable(context.method.getAnnotation(CommandDocs.Since.class)).map(CommandDocs.Since::value).orElse(null),
                        Optional.ofNullable(context.method.getAnnotation(CommandDocs.Id.class)).map(CommandDocs.Id::value).orElse(null)
                ),
                REGISTERED_VARIANT_COMPARATOR
        );
    }

    //  TODO may need to split requirements so it will be faster and joined stuff
    private RequirementSet resolveRequirementsForBranch(int index, RequirementSet methodRequirements) {
        return index == 0
                ? methodRequirements
                : new RequirementSet();
    }

    private boolean isEmptyArgs(String[] split) {
        return split.length == 0 || split.length == 1 && split[0].isEmpty();
    }

    private CommandInfo generateCommandInfo(Method method) {
        List<Annotation[]> annotations = new ArrayList<>();

        annotations.add(method.getAnnotations());
        for (Method targetMethod : MethodUtils.getMethodsFromSuperClassAndInterface(method))
            annotations.add(targetMethod.getAnnotations());

        return CommandInfo.createFromAnnotations(annotations);
    }

    private CommandOption createKeywordOption(CommandOption currentCommandOption, boolean ignoreCase, KeywordToken keywordToken, RequirementSet requirements, List<Requirement> requirementsResult) {
        Map<String, CommandBranchProcessor> keywordMap = ignoreCase
                ? currentCommandOption.getKeywordIgnoreCaseMap()
                : currentCommandOption.getKeywordMap();

        String keyword = ignoreCase
                ? keywordToken.getKeyword().toLowerCase()
                : keywordToken.getKeyword();

        CommandBranchProcessor branchProcessor = keywordMap.computeIfAbsent(keyword, key -> new CommandBranchProcessor(commandManager));
        return createCommandOption(requirements, branchProcessor, requirementsResult);
    }

    private CommandOption createArgumentOption(CommandOption currentCommandOption, UnionArgumentParserToken unionArgumentParserToken, Map<String, ArgumentParser<?>> parserMap, RequirementSet requirements, List<RegisterArgumentParser<?>> parsersResult, List<Requirement> requirementsResult, ArgumentParser<?> fallbackParser) {
        RegisterArgumentParser<?> parser;
        Exception exception = null;
        try {
            parser = unionArgumentParserToken.getParser(parserMap);
        } catch (Exception e) {
            exception = e;
            parser = null;
        }

        if (parser == null && fallbackParser != null) {
            commandManager.getLogger().warning("Parser not found for: [" + String.join(", ", unionArgumentParserToken.getParserNames()) + "] using fallback parser: " + fallbackParser.getClass().getSimpleName());
            parser = new RegisterArgumentParser<>(
                    fallbackParser,
                    unionArgumentParserToken.optionalNotMatch(),
                    unionArgumentParserToken.isOptional(),
                    unionArgumentParserToken.getParameterName()
                            .orElse(null)
            );
        }

        if (parser == null) {
            if (exception != null)
                throw new RuntimeException(exception);

            throw new IllegalArgumentException("Parser not found & no fallback: [" + String.join(", ", unionArgumentParserToken.getParserNames()) + "]");
        }

        return createArgumentOption(currentCommandOption, parser, requirements, parsersResult, requirementsResult);
    }

    private CommandOption createArgumentOption(CommandOption currentCommandOption, ArgumentParserToken argumentParserToken, Map<String, ArgumentParser<?>> parserMap, RequirementSet requirements, List<RegisterArgumentParser<?>> parsersResult, List<Requirement> requirementsResult, ArgumentParser<?> fallbackParser) {
        RegisterArgumentParser<?> parser;
        try {
            parser = argumentParserToken.getParser(parserMap);
        } catch (Exception e) {
            parser = null;
        }

        if (parser == null && fallbackParser != null) {
            commandManager.getLogger().warning("Parser not found for: " + argumentParserToken.getParserName() + " using fallback parser: " + fallbackParser.getClass().getSimpleName());
            parser = new RegisterArgumentParser<>(
                    fallbackParser,
                    argumentParserToken.optionalNotMatch(),
                    argumentParserToken.isOptional(),
                    argumentParserToken.getParameterName()
                            .orElse(null)
            );
        }

        if (parser == null)
            throw new IllegalArgumentException("Parser not found & no fallback: " + argumentParserToken.getParserName());

        return createArgumentOption(currentCommandOption, parser, requirements, parsersResult, requirementsResult);
    }

    private CommandOption createArgumentOption(CommandOption currentCommandOption, RegisterArgumentParser<?> parser, RequirementSet requirements, List<RegisterArgumentParser<?>> parsersResult, List<Requirement> requirementsResult) {
        Entry<RegisterArgumentParser<?>, CommandBranchProcessor> entryArgument = currentCommandOption.getArgumentTypeHandlerMap().stream()
                .filter(entry -> entry.key().equals(parser))
                .findAny()
                .orElse(null);

        CommandBranchProcessor commandBranchProcessor = entryArgument == null
                ? null
                : entryArgument.value();

        if (commandBranchProcessor == null) {
            commandBranchProcessor = new CommandBranchProcessor(commandManager);
            CollectionHelpers.addElementSorted(
                    currentCommandOption.getArgumentTypeHandlerMap(),
                    new Entry<>(
                            parser,
                            commandBranchProcessor
                    ),
                    (a, b) -> b.key().compareTo(a.key())
            );
        }

        parsersResult.add(entryArgument == null ? parser : entryArgument.key());

        if (parser.isOptional()) {
            CommandBranchProcessor branchProcessor = currentCommandOption.getOptionalArgumentTypeHandlerMap().stream()
                    .filter(entry -> entry.key().equals(parser))
                    .findAny()
                    .map(Entry::value)
                    .orElse(null);

            if (branchProcessor == null) {
                branchProcessor = commandBranchProcessor;
                CollectionHelpers.addElementSorted(
                        currentCommandOption.getOptionalArgumentTypeHandlerMap(),
                        new Entry<>(
                                parser,
                                branchProcessor
                        ),
                        (a, b) -> b.key().compareTo(a.key())
                );
            }
        }

        return createCommandOption(requirements, commandBranchProcessor, requirementsResult);
    }

    private CommandOption createCommandOption(RequirementSet requirements, CommandBranchProcessor branchProcessor, List<Requirement> requirementsResult) {
        CommandOption cmdOption = branchProcessor.objectMap.stream()
                .filter(entry -> entry.key().equals(requirements))
                .findAny()
                .map(Entry::value)
                .orElse(null);

        if (cmdOption == null) {
            cmdOption = new CommandOption(commandManager);
            branchProcessor.objectMap.add(new Entry<>(
                    requirements,
                    cmdOption
            ));
        }

        requirementsResult.addAll(requirements);

        return cmdOption;
    }

    private Set<Requirement> findAllRequirements(CommandNode commandNode, Class<?> clazz) {
        Set<Requirement> requirements = new HashSet<>();

        for (Class<?> c : ClassUtils.getSuperClassAndInterfaces(clazz)) {
            requirements.addAll(RequirementFactory.createRequirementSet(commandNode, c.getAnnotations(), commandManager.requirementFactories, commandManager.getExternalRequirementFactories()));
        }

        return requirements;
    }

    private Set<Requirement> findAllRequirements(CommandNode commandNode, Method method) {
        Set<Requirement> requirements = new HashSet<>(RequirementFactory.createRequirementSet(commandNode, method.getAnnotations(), commandManager.requirementFactories, commandManager.getExternalRequirementFactories()));
        for (Method target : MethodUtils.getMethodsFromSuperClassAndInterface(method)) {
            requirements.addAll(RequirementFactory.createRequirementSet(commandNode, target.getAnnotations(), commandManager.requirementFactories, commandManager.getExternalRequirementFactories()));
        }

        return requirements;
    }

     record ParserSubCommandContext(
            Method method,
            SubCommand subCommand,
            Class<?> clazz,
            CommandNode commandNode,
            CommandOption commandOption,
            Map<String, ArgumentParser<?>> classParsers,
            Map<String, ArgumentParser<?>> argumentTypeHandlerMap,
            RequirementSet requirementSet
    ) {

    }

    public CommandInfo getCommandInfo() {
        return commandInfo;
    }

    public List<RegisteredCommandNode> getCommands() {
        return commands;
    }

    public List<VirtualCommandNode> getVirtualNodes() {
        return virtualNodes;
    }

    public CommandBranchProcessor getCommandBranchProcessor() {
        return commandBranchProcessor;
    }

    public Iterable<HandleExceptionVariant> getHandleExceptionVariants() {
        return handleExceptionVariants;
    }
}
