package com.schoolmanagement;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Verifies module boundaries (no cycles, only public APIs and events used across modules). */
class ModularityTests {

    private static final ApplicationModules MODULES = ApplicationModules.of(SchoolManagementApplication.class);

    @Test
    void verifiesModuleBoundaries() {
        MODULES.verify();
    }

    @Test
    void detectsAllBusinessModules() {
        List<String> names = MODULES.stream().map(ApplicationModule::getIdentifier).map(Object::toString).toList();
        assertThat(names).contains("core", "identity", "students", "academics", "examinations", "finance", "hr",
                "payroll", "timetable", "events", "accounting", "communications", "audit", "reporting", "shared");
    }

    @Test
    void writesModuleDocumentation() {
        new Documenter(MODULES).writeModulesAsPlantUml().writeIndividualModulesAsPlantUml();
    }
}
