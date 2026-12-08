package com.acme.cxf;

import com.acme.cxf.api.HelloService;
import com.acme.cxf.impl.HelloServiceImpl;
import com.acme.cxf.model.Person;
import com.acme.cxf.security.UTPasswordCallback;
import jakarta.xml.ws.soap.SOAPFaultException;
import org.apache.cxf.endpoint.Server;
import org.apache.cxf.frontend.ClientProxy;
import org.apache.cxf.jaxws.JaxWsProxyFactoryBean;
import org.apache.cxf.jaxws.JaxWsServerFactoryBean;
import org.apache.cxf.ws.security.wss4j.WSS4JInInterceptor;
import org.apache.cxf.ws.security.wss4j.WSS4JOutInterceptor;
import org.apache.wss4j.common.ext.WSPasswordCallback;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.security.auth.callback.CallbackHandler;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests d'integration : on publie les deux endpoints (normal + securise) sur le port 9095,
 * puis on les appelle comme un vrai client SOAP.
 */
class HelloServiceTest {

  static final String BASE = "http://localhost:9095/services";
  static Server plain, secure;

  @BeforeAll
  static void start() {
    JaxWsServerFactoryBean f1 = new JaxWsServerFactoryBean();
    f1.setServiceClass(HelloServiceImpl.class);
    f1.setAddress(BASE + "/hello");
    plain = f1.create();

    Map<String, Object> inProps = new HashMap<>();
    inProps.put("action", "UsernameToken");
    inProps.put("passwordType", "PasswordText");
    inProps.put("passwordCallbackRef", new UTPasswordCallback(Map.of("student", "secret123")));
    JaxWsServerFactoryBean f2 = new JaxWsServerFactoryBean();
    f2.setServiceClass(HelloServiceImpl.class);
    f2.setAddress(BASE + "/hello-secure");
    secure = f2.create();
    secure.getEndpoint().getInInterceptors().add(new WSS4JInInterceptor(inProps));
  }

  @AfterAll
  static void stop() {
    plain.destroy();
    secure.destroy();
  }

  private static HelloService proxy(String path) {
    JaxWsProxyFactoryBean f = new JaxWsProxyFactoryBean();
    f.setServiceClass(HelloService.class);
    f.setAddress(BASE + path);
    return (HelloService) f.create();
  }

  private static HelloService secureProxy(String user, String password) {
    HelloService port = proxy("/hello-secure");
    Map<String, Object> out = new HashMap<>();
    out.put("action", "UsernameToken");
    out.put("user", user);
    out.put("passwordType", "PasswordText");
    out.put("passwordCallbackRef", (CallbackHandler) cbs -> {
      for (var cb : cbs) if (cb instanceof WSPasswordCallback pc) pc.setPassword(password);
    });
    ClientProxy.getClient(port).getOutInterceptors().add(new WSS4JOutInterceptor(out));
    return port;
  }

  @Test
  void wsdlContientLesCinqSections() throws Exception {
    String wsdl;
    try (InputStream in = new URL(BASE + "/hello?wsdl").openStream()) {
      wsdl = new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
    assertTrue(wsdl.contains("<wsdl:types>"));
    assertTrue(wsdl.contains("<wsdl:message name=\"SayHello\">"));
    assertTrue(wsdl.contains("<wsdl:portType name=\"HelloService\">"));
    assertTrue(wsdl.contains("<wsdl:binding"));
    assertTrue(wsdl.contains("<wsdl:service name=\"HelloService\">"));
    assertTrue(wsdl.contains("name=\"person\""), "le type JAXB person doit etre dans le XSD");
  }

  @Test
  void sayHello() {
    assertEquals("Bonjour, Karim", proxy("/hello").sayHello("Karim"));
  }

  @Test
  void findPersonEstSerialiseParJaxb() {
    Person p = proxy("/hello").findPersonById("P-777");
    assertEquals("P-777", p.getId());
    assertEquals("Ada Lovelace", p.getName());
    assertEquals(36, p.getAge());
  }

  @Test
  void endpointSecuriseAccepteUnTokenValide() {
    assertEquals("Bonjour, student", secureProxy("student", "secret123").sayHello("student"));
  }

  @Test
  void endpointSecuriseRefuseSansToken() {
    SOAPFaultException ex = assertThrows(SOAPFaultException.class, () -> proxy("/hello-secure").sayHello("x"));
    System.out.println("Sans token -> SOAP Fault : " + ex.getMessage());
  }

  @Test
  void endpointSecuriseRefuseMauvaisMotDePasse() {
    SOAPFaultException ex = assertThrows(SOAPFaultException.class,
        () -> secureProxy("student", "mauvais").sayHello("x"));
    System.out.println("Mauvais mot de passe -> SOAP Fault : " + ex.getMessage());
  }
}
