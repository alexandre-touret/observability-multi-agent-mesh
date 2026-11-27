package info.touret.observabilityagent.remediation;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.onionArchitecture;

@AnalyzeClasses(packages = {
        ArchitectureTest.APPLICATION_ROOT_PACKAGE,
        ArchitectureTest.DOMAIN_ROOT_PACKAGE,
        ArchitectureTest.INFRASTRUCTURE_ROOT_PACKAGE
}, importOptions = ImportOption.DoNotIncludeTests.class)
public class ArchitectureTest {

    public static final String DOMAIN_ROOT_PACKAGE = "info.touret.observabilityagent.remediation.domain";
    public static final String APPLICATION_ROOT_PACKAGE = "info.touret.observabilityagent.remediation.application";
    public static final String INFRASTRUCTURE_ROOT_PACKAGE = "info.touret.observabilityagent.remediation.infrastructure";

    @ArchTest
    public static final ArchRule should_respect_onion_architecture =
            onionArchitecture()
                    .domainModels("..domain.model..")
                    .domainServices("..domain.(service|port|exception)..")
                    .applicationServices("..application..")
                    .adapter("rest", "..infrastructure.adapter.inbound.rest..")
                    .adapter("a2a", "..infrastructure.adapter.(inbound|outbound).a2a..")
                    .adapter("llm", "..infrastructure.adapter.outbound.llm..")
                    .adapter("git", "..infrastructure.adapter.outbound.git..")
                    .adapter("docker", "..infrastructure.adapter.outbound.docker..")
                    .adapter("sentinel", "..infrastructure.adapter.outbound.sentinel..")
                    .ensureAllClassesAreContainedInArchitecture();

    @ArchTest
    public static final ArchRule domain_should_not_depend_on_jakarta =
            noClasses().that().resideInAPackage(DOMAIN_ROOT_PACKAGE + "..")
                    .should().accessClassesThat().resideInAPackage("jakarta..");

    @ArchTest
    public static final ArchRule domain_should_have_no_external_dependency =
            classes().that().resideInAPackage(DOMAIN_ROOT_PACKAGE + "..")
                    .should().onlyAccessClassesThat()
                    .resideInAnyPackage(DOMAIN_ROOT_PACKAGE + "..", "java..", "org.slf4j..");

    @ArchTest
    public static final ArchRule application_layer_should_not_depend_on_infrastructure =
            noClasses().that().resideInAPackage(APPLICATION_ROOT_PACKAGE + "..")
                    .should().accessClassesThat().resideInAPackage(INFRASTRUCTURE_ROOT_PACKAGE + "..");

    @ArchTest
    public static final ArchRule infrastructure_layer_should_not_depend_on_application_internals =
            noClasses().that().resideInAPackage(INFRASTRUCTURE_ROOT_PACKAGE + "..")
                    .should().accessClassesThat().resideInAPackage(APPLICATION_ROOT_PACKAGE + ".usecase..");
}
