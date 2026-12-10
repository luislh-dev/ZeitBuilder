package com.zeitbuilder.zeitbuilder.testdata.example;

public class PersonDTO {
    private String id;
    private String firstName;
    private String lastName;
    private String email;

    public PersonDTO() {
    }

    protected PersonDTO(PersonDTOBuilder builder) {
        this.id = builder.id;
        this.firstName = builder.firstName;
        this.lastName = builder.lastName;
        this.email = builder.email;
    }

    public static PersonDTOBuilder builder() {
        return new PersonDTOBuilder();
    }

    public PersonDTOBuilder toBuilder() {
        return new PersonDTOBuilder(this);
    }

    public String getId() {
        return id;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getEmail() {
        return email;
    }

    public static class PersonDTOBuilder {
        private String id;
        private String firstName;
        private String lastName;
        private String email;

        public PersonDTOBuilder() {
        }

        protected PersonDTOBuilder(PersonDTO source) {
            this.id = source.id;
            this.firstName = source.firstName;
            this.lastName = source.lastName;
            this.email = source.email;
        }

        public PersonDTOBuilder id(String id) {
            this.id = id;
            return this;
        }

        public PersonDTOBuilder firstName(String firstName) {
            this.firstName = firstName;
            return this;
        }

        public PersonDTOBuilder lastName(String lastName) {
            this.lastName = lastName;
            return this;
        }

        public PersonDTOBuilder email(String email) {
            this.email = email;
            return this;
        }

        public PersonDTO build() {
            return new PersonDTO(this);
        }
    }
}
