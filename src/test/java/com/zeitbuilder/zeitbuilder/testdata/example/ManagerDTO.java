package com.zeitbuilder.zeitbuilder.testdata.example;

public class ManagerDTO extends EmployeeDTO {
    private int teamSize;
    private double budget;

    public ManagerDTO() {
    }

    protected ManagerDTO(ManagerDTOBuilder builder) {
        super(builder);
        this.teamSize = builder.teamSize;
        this.budget = builder.budget;
    }

    public static ManagerDTOBuilder builder() {
        return new ManagerDTOBuilder();
    }

    @Override
    public ManagerDTOBuilder toBuilder() {
        return new ManagerDTOBuilder(this);
    }

    public int getTeamSize() {
        return teamSize;
    }

    public double getBudget() {
        return budget;
    }

    public static class ManagerDTOBuilder extends EmployeeDTOBuilder {
        private int teamSize;
        private double budget;

        public ManagerDTOBuilder() {
        }

        protected ManagerDTOBuilder(ManagerDTO source) {
            super(source);
            this.teamSize = source.teamSize;
            this.budget = source.budget;
        }

        public ManagerDTOBuilder teamSize(int teamSize) {
            this.teamSize = teamSize;
            return this;
        }

        public ManagerDTOBuilder budget(double budget) {
            this.budget = budget;
            return this;
        }

        @Override
        public ManagerDTOBuilder employeeId(String employeeId) {
            super.employeeId(employeeId);
            return this;
        }

        @Override
        public ManagerDTOBuilder department(String department) {
            super.department(department);
            return this;
        }

        @Override
        public ManagerDTOBuilder salary(double salary) {
            super.salary(salary);
            return this;
        }

        @Override
        public ManagerDTOBuilder id(String id) {
            super.id(id);
            return this;
        }

        @Override
        public ManagerDTOBuilder firstName(String firstName) {
            super.firstName(firstName);
            return this;
        }

        @Override
        public ManagerDTOBuilder lastName(String lastName) {
            super.lastName(lastName);
            return this;
        }

        @Override
        public ManagerDTOBuilder email(String email) {
            super.email(email);
            return this;
        }

        @Override
        public ManagerDTO build() {
            return new ManagerDTO(this);
        }
    }
}
