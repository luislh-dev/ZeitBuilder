package com.zeitbuilder.zeitbuilder.testdata.example;

import org.junit.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Prueba en ejecución los builders extensibles de este paquete (con la misma forma que genera el plugin).
 */
public class ExtensibleBuilderRuntimeTest {

	@Test
	public void settersOfAnyLevelCanBeChainedInAnyOrder() {
		ManagerDTO manager = ManagerDTO.builder()
			.firstName("Ada")
			.teamSize(5)
			.department("R&D")
			.id("42")
			.build();

		assertThat(manager.getFirstName()).isEqualTo("Ada");
		assertThat(manager.getId()).isEqualTo("42");
		assertThat(manager.getDepartment()).isEqualTo("R&D");
		assertThat(manager.getTeamSize()).isEqualTo(5);
	}

	@Test
	public void toBuilderCopiesInheritedFields() {
		ManagerDTO original = ManagerDTO.builder()
			.id("1").firstName("Ada").email("ada@example.com")
			.employeeId("E-1").salary(100.0)
			.teamSize(3).budget(1000.0)
			.build();

		ManagerDTO copy = original.toBuilder().teamSize(4).build();

		assertThat(copy.getId()).isEqualTo("1");
		assertThat(copy.getFirstName()).isEqualTo("Ada");
		assertThat(copy.getEmail()).isEqualTo("ada@example.com");
		assertThat(copy.getEmployeeId()).isEqualTo("E-1");
		assertThat(copy.getSalary()).isEqualTo(100.0);
		assertThat(copy.getBudget()).isEqualTo(1000.0);
		assertThat(copy.getTeamSize()).isEqualTo(4);
	}

	@Test
	public void toBuilderThroughParentTypeKeepsRuntimeType() {
		PersonDTO person = DeveloperDTO.builder().programmingLanguage("Java").firstName("Linus").build();

		PersonDTO copy = person.toBuilder().lastName("T").build();

		assertThat(copy).isInstanceOf(DeveloperDTO.class);
		assertThat(((DeveloperDTO) copy).getProgrammingLanguage()).isEqualTo("Java");
		assertThat(copy.getFirstName()).isEqualTo("Linus");
		assertThat(copy.getLastName()).isEqualTo("T");
	}
}
