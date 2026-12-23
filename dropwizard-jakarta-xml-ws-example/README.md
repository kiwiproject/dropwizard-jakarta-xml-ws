# Example Application

`JakartaXmlWsExampleApplication` is a Dropwizard application that shows how to use
[dropwizard-jakarta-xml-ws](../README.md).

## Running

You need JDK 17 or later and Maven. From the root of the repository:

```bash
./run-examples.sh
```

This builds the project (skipping tests) and starts the application using [config.yaml](config.yaml).
The application is ready when it logs `Jakarta XML Web Services Example is ready!`. Stop it with Ctrl-C.

It uses two ports:

* **8080**: the SOAP services and REST resources
* **8081**: the Dropwizard admin interface, e.g. http://localhost:8081/healthcheck

The data is held in an in-memory H2 database, so it is lost when the application stops.

## SOAP services

Append `?wsdl` to a service URL to see its WSDL, e.g. http://localhost:8080/soap/simple?wsdl

| URL path | Implementation | Operations | Demonstrates |
|----------|----------------|------------|--------------|
| `/soap/simple`, `/api2/simple` | `SimpleService` | `echo` | A minimal service, published by two bundle instances |
| `/soap/javafirst` | `JavaFirstServiceImpl` | `Echo` | Java-first development, basic authentication, `WebServiceContext`, metrics |
| `/soap/wsdlfirst` | `WsdlFirstServiceImpl` | `echo`, `nonBlockingEcho` | WSDL-first development, `@UseAsyncMethod`, server handler, CXF logging interceptors |
| `/soap/hibernate`, `/api2/hibernate` | `HibernateExampleService` | `createPerson`, `getPerson`, `getPersons` | `@UnitOfWork`, `@Valid` |
| `/soap/mtom` | `MtomServiceImpl` | `hello` | WSDL-first MTOM attachments |

`/soap/javafirst` accepts any username with the password `secret`.

The WSDL-first services are generated from the files in
[src/main/resources/META-INF](src/main/resources/META-INF) by `cxf-codegen-plugin`, which is configured
in [pom.xml](pom.xml).

## REST resources

Each of these calls one of the SOAP services above, to show the client side.

| URL path | Resource | Demonstrates |
|----------|----------|--------------|
| `/wsdlfirstclient` | `AccessWsdlFirstServiceResource` | A client with a Jakarta XML Web Services handler |
| `/mtomclient` | `AccessMtomServiceResource` | A client with MTOM enabled |
| `/javafirstclient` | `AccessProtectedServiceResource` | A client with basic authentication and CXF interceptors |

## Trying it out

### Using curl

Call a REST resource:

```bash
curl http://localhost:8080/wsdlfirstclient
```

Call a SOAP service:

```bash
curl http://localhost:8080/soap/simple \
  -H 'Content-Type: text/xml; charset=utf-8' \
  -d '<soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/"
                     xmlns:ex="http://ws.example.ws.xml.jakarta.dropwizard.kiwiproject.org/">
        <soap:Body><ex:echo><arg0>howdy</arg0></ex:echo></soap:Body>
      </soap:Envelope>'
```

Add `-u johndoe:secret` for the protected service.

### Using Bruno

The [bruno](bruno) folder is a [Bruno](https://www.usebruno.com/) collection with a request for each
operation. In Bruno, choose **Open Collection**, select that folder, and pick the `local` environment.

In the Hibernate folder, run `createPerson` first. The `getPerson` requests look for the person with ID 1.

To run the whole collection from the command line, start the application, then:

```bash
cd dropwizard-jakarta-xml-ws-example/bruno
npx @usebruno/cli run -r --env local
```

## Changing the port

The REST resources call the SOAP services at `clientBaseUrl`, which defaults to `http://localhost:8080`.
If you change the application port, change both settings in `config.yaml`:

```yaml
server:
  applicationConnectors:
    - type: http
      port: 9090
clientBaseUrl: http://localhost:9090
```

If you use the Bruno collection, also change `baseUrl` in its `local` environment.
