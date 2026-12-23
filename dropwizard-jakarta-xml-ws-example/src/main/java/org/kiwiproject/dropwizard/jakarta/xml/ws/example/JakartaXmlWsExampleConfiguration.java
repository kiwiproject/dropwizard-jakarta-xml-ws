package org.kiwiproject.dropwizard.jakarta.xml.ws.example;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.dropwizard.core.Configuration;
import io.dropwizard.db.DataSourceFactory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public class JakartaXmlWsExampleConfiguration extends Configuration {

    @Valid
    @NotNull
    @JsonProperty
    private DataSourceFactory database = new DataSourceFactory();

    /**
     * The base URL the example REST resources use to call the SOAP services in this application.
     * Change this if you change the application connector port.
     */
    @NotNull
    @JsonProperty
    private String clientBaseUrl = "http://localhost:8080";

    public DataSourceFactory getDatabaseConfiguration() {
        return database;
    }

    public String getClientBaseUrl() {
        return clientBaseUrl;
    }
}
