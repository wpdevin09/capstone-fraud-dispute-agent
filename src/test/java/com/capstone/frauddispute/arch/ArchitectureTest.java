package com.capstone.frauddispute.arch;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "com.capstone.frauddispute", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String BASE = "com.capstone.frauddispute.";
    private static final String[] AI = {"org.springframework.ai..", "dev.langchain4j.."};

    @ArchTest
    static final ArchRule domainIsFrameworkNeutral = noClasses().that().resideInAnyPackage(BASE + "domain..", BASE + "validation..", BASE + "rules..")
            .should().dependOnClassesThat().resideInAnyPackage(AI);

    @ArchTest
    static final ArchRule applicationAndApiDoNotTouchAiFrameworks = noClasses().that().resideInAnyPackage(BASE + "application..", BASE + "api..", BASE + "persistence..")
            .should().dependOnClassesThat().resideInAnyPackage(AI);

    @ArchTest
    static final ArchRule apiOnlyCallsApplication = noClasses().that().resideInAPackage(BASE + "api..")
            .should().dependOnClassesThat().resideInAnyPackage(BASE + "agent..", BASE + "tools..", BASE + "persistence..", BASE + "rules..");

    @ArchTest
    static final ArchRule rulesNeverDependOnModelsOrTools = noClasses().that().resideInAPackage(BASE + "rules..")
            .should().dependOnClassesThat().resideInAnyPackage(BASE + "agent..", BASE + "tools..", BASE + "knowledge..", BASE + "memory..");

    @ArchTest
    static final ArchRule domainDoesNotDependOnOtherLayers = noClasses().that().resideInAPackage(BASE + "domain..")
            .should().dependOnClassesThat().resideInAnyPackage(BASE + "application..", BASE + "api..", BASE + "agent..", BASE + "tools..", BASE + "persistence..");

    @ArchTest
    static final ArchRule onlyAgentAndToolAdaptersUseLlmFrameworkAnnotations = noClasses().that().resideOutsideOfPackages(BASE + "agent..", BASE + "tools..", BASE + "memory..", BASE + "knowledge..", BASE + "config..")
            .should().dependOnClassesThat().resideInAnyPackage("dev.langchain4j..");
}
