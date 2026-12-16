package info.touret.observabilityagent.diagnostic;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;
import static com.tngtech.archunit.library.Architectures.onionArchitecture;

@AnalyzeClasses(packages = {
        ArchitectureTest.APPLICATION_ROOT_PACKAGE,
        ArchitectureTest.DOMAIN_ROOT_PACKAGE,
        ArchitectureTest.INFRASTRUCTURE_ROOT_PACKAGE
}, importOptions = ImportOption.DoNotIncludeTests.class)
public class ArchitectureTest {

    public static final String DOMAIN_ROOT_PACKAGE = "info.touret.observabilityagent.diagnostic.domain";
    public static final String APPLICATION_ROOT_PACKAGE = "info.touret.observabilityagent.diagnostic.application";
    public static final String INFRASTRUCTURE_ROOT_PACKAGE = "info.touret.observabilityagent.diagnostic.infrastructure";

    @ArchTest
    public static final ArchRule should_respect_onion_architecture =
            onionArchitecture()
                    .domainModels("..domain.model..")
                    .domainServices("..domain.(service|port|exception)..")
                    .applicationServices("..application..")
                    .adapter("rest", "..infrastructure.adapter.inbound.rest..")
                    .adapter("a2a", "..infrastructure.adapter.(inbound|outbound).a2a..")
                    .adapter("llm", "..infrastructure.adapter.outbound.llm..")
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

    @ArchTest
    public static final ArchRule rest_adapters_should_not_have_direct_jaxrs_annotations =
            noClasses().that().resideInAPackage(INFRASTRUCTURE_ROOT_PACKAGE + ".adapter.inbound.rest..")
                    .and().areNotInterfaces()
                    .and().haveSimpleNameEndingWith("Resource")
                    .should().beAnnotatedWith("jakarta.ws.rs.Path")
                    .orShould().beAnnotatedWith("jakarta.ws.rs.Produces")
                    .orShould().beAnnotatedWith("jakarta.ws.rs.Consumes");

    @ArchTest
    public static final ArchRule rest_adapter_methods_should_not_have_direct_jaxrs_annotations =
            noMethods().that().areDeclaredInClassesThat()
                    .resideInAPackage(INFRASTRUCTURE_ROOT_PACKAGE + ".adapter.inbound.rest..")
                    .and().areDeclaredInClassesThat().areNotInterfaces()
                    .and().areDeclaredInClassesThat().haveSimpleNameEndingWith("Resource")
                    .should().beAnnotatedWith("jakarta.ws.rs.Path")
                    .orShould().beAnnotatedWith("jakarta.ws.rs.GET")
                    .orShould().beAnnotatedWith("jakarta.ws.rs.POST")
                    .orShould().beAnnotatedWith("jakarta.ws.rs.PUT")
                    .orShould().beAnnotatedWith("jakarta.ws.rs.DELETE")
                    .orShould().beAnnotatedWith("jakarta.ws.rs.Produces")
                    .orShould().beAnnotatedWith("jakarta.ws.rs.Consumes");

    @ArchTest
    public static final ArchRule rest_resources_must_implement_generated_api_interface =
            classes().that().resideInAPackage(INFRASTRUCTURE_ROOT_PACKAGE + ".adapter.inbound.rest..")
                    .and().areNotInterfaces()
                    .and().haveSimpleNameEndingWith("Resource")
                    .should().implement(JavaClass.Predicates.resideInAPackage("..infrastructure.adapter.inbound.rest.api.."));

    @ArchTest
    public static final ArchRule outbound_a2a_adapter_must_not_use_raw_http_client =
            noClasses().that().resideInAPackage(INFRASTRUCTURE_ROOT_PACKAGE + ".adapter.outbound.a2a..")
                    .should().dependOnClassesThat().resideInAPackage("java.net.http..");
}
