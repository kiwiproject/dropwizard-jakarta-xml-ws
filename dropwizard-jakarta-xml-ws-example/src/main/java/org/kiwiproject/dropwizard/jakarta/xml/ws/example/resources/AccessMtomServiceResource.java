package org.kiwiproject.dropwizard.jakarta.xml.ws.example.resources;

import com.codahale.metrics.annotation.Timed;
import jakarta.activation.DataHandler;
import jakarta.mail.util.ByteArrayDataSource;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import ws.example.ws.xml.jakarta.dropwizard.kiwiproject.org.mtomservice.MtomService;
import ws.example.ws.xml.jakarta.dropwizard.kiwiproject.org.mtomservice.ObjectFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Path("/mtomclient")
@Produces(MediaType.TEXT_PLAIN)
public class AccessMtomServiceResource {

    final MtomService mtomServiceClient;

    public AccessMtomServiceResource(MtomService mtomServiceClient) {
        this.mtomServiceClient = mtomServiceClient;
    }

    @GET
    @Timed
    public String getFoo() {

        var objectFactory = new ObjectFactory();
        var hello = objectFactory.createHello();
        hello.setTitle("Hello");
        hello.setBinary(new DataHandler(new ByteArrayDataSource("test".getBytes(), "text/plain")));

        var helloResponse = mtomServiceClient.hello(hello);

        try (var inputStream = helloResponse.getBinary().getInputStream()) {
            var content = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
            return "Hello response: " + helloResponse.getTitle() + ", " + content + " at " + LocalDateTime.now(ZoneId.systemDefault());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

}
