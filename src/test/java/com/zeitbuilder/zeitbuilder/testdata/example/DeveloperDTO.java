package com.zeitbuilder.zeitbuilder.testdata.example;

public class DeveloperDTO extends EmployeeDTO {
    private String programmingLanguage;
    private String githubProfile;

    public DeveloperDTO() {
    }

    protected DeveloperDTO(DeveloperDTOBuilder builder) {
        super(builder);
        this.programmingLanguage = builder.programmingLanguage;
        this.githubProfile = builder.githubProfile;
    }

    public static DeveloperDTOBuilder builder() {
        return new DeveloperDTOBuilder();
    }

    @Override
    public DeveloperDTOBuilder toBuilder() {
        return new DeveloperDTOBuilder(this);
    }

    public String getProgrammingLanguage() {
        return programmingLanguage;
    }

    public String getGithubProfile() {
        return githubProfile;
    }

    public static class DeveloperDTOBuilder extends EmployeeDTOBuilder {
        private String programmingLanguage;
        private String githubProfile;

        public DeveloperDTOBuilder() {
        }

        protected DeveloperDTOBuilder(DeveloperDTO source) {
            super(source);
            this.programmingLanguage = source.programmingLanguage;
            this.githubProfile = source.githubProfile;
        }

        public DeveloperDTOBuilder programmingLanguage(String programmingLanguage) {
            this.programmingLanguage = programmingLanguage;
            return this;
        }

        public DeveloperDTOBuilder githubProfile(String githubProfile) {
            this.githubProfile = githubProfile;
            return this;
        }

        @Override
        public DeveloperDTOBuilder employeeId(String employeeId) {
            super.employeeId(employeeId);
            return this;
        }

        @Override
        public DeveloperDTOBuilder department(String department) {
            super.department(department);
            return this;
        }

        @Override
        public DeveloperDTOBuilder salary(double salary) {
            super.salary(salary);
            return this;
        }

        @Override
        public DeveloperDTOBuilder id(String id) {
            super.id(id);
            return this;
        }

        @Override
        public DeveloperDTOBuilder firstName(String firstName) {
            super.firstName(firstName);
            return this;
        }

        @Override
        public DeveloperDTOBuilder lastName(String lastName) {
            super.lastName(lastName);
            return this;
        }

        @Override
        public DeveloperDTOBuilder email(String email) {
            super.email(email);
            return this;
        }

        @Override
        public DeveloperDTO build() {
            return new DeveloperDTO(this);
        }
    }
}
