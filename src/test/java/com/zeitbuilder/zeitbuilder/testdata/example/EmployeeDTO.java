package com.zeitbuilder.zeitbuilder.testdata.example;

public class EmployeeDTO extends PersonDTO {
    private String employeeId;
    private String department;
    private double salary;

    public EmployeeDTO() {
    }

    protected EmployeeDTO(EmployeeDTOBuilder builder) {
        super(builder);
        this.employeeId = builder.employeeId;
        this.department = builder.department;
        this.salary = builder.salary;
    }

    public static EmployeeDTOBuilder builder() {
        return new EmployeeDTOBuilder();
    }

    @Override
    public EmployeeDTOBuilder toBuilder() {
        return new EmployeeDTOBuilder(this);
    }

    public String getEmployeeId() {
        return employeeId;
    }

    public String getDepartment() {
        return department;
    }

    public double getSalary() {
        return salary;
    }

    public static class EmployeeDTOBuilder extends PersonDTOBuilder {
        private String employeeId;
        private String department;
        private double salary;

        public EmployeeDTOBuilder() {
        }

        protected EmployeeDTOBuilder(EmployeeDTO source) {
            super(source);
            this.employeeId = source.employeeId;
            this.department = source.department;
            this.salary = source.salary;
        }

        public EmployeeDTOBuilder employeeId(String employeeId) {
            this.employeeId = employeeId;
            return this;
        }

        public EmployeeDTOBuilder department(String department) {
            this.department = department;
            return this;
        }

        public EmployeeDTOBuilder salary(double salary) {
            this.salary = salary;
            return this;
        }

        @Override
        public EmployeeDTOBuilder id(String id) {
            super.id(id);
            return this;
        }

        @Override
        public EmployeeDTOBuilder firstName(String firstName) {
            super.firstName(firstName);
            return this;
        }

        @Override
        public EmployeeDTOBuilder lastName(String lastName) {
            super.lastName(lastName);
            return this;
        }

        @Override
        public EmployeeDTOBuilder email(String email) {
            super.email(email);
            return this;
        }

        @Override
        public EmployeeDTO build() {
            return new EmployeeDTO(this);
        }
    }
}
