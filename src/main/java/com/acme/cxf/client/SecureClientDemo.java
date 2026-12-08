package com.acme.cxf.client;

import com.acme.cxf.api.HelloService;
import org.apache.cxf.endpoint.Client;
import org.apache.cxf.frontend.ClientProxy;
import org.apache.cxf.jaxws.JaxWsProxyFactoryBean;
import org.apache.cxf.ws.security.wss4j.WSS4JOutInterceptor;
import org.apache.wss4j.common.ext.WSPasswordCallback;

import javax.security.auth.callback.CallbackHandler;
import java.util.HashMap;
import java.util.Map;

/**
 * Client du endpoint securise : un intercepteur OUT (WSS4J) ajoute le header
 * <wsse:Security><wsse:UsernameToken> a chaque requete SOAP.
 */
public class SecureClientDemo {
  public static void main(String[] args) {
    String user = args.length > 0 ? args[0] : "student";
    String password = args.length > 1 ? args[1] : "secret123";

    JaxWsProxyFactoryBean factory = new JaxWsProxyFactoryBean();
    factory.setServiceClass(HelloService.class);
    factory.setAddress("http://localhost:8080/services/hello-secure");
    HelloService port = (HelloService) factory.create();

    Map<String, Object> outProps = new HashMap<>();
    outProps.put("action", "UsernameToken");
    outProps.put("user", user);
    outProps.put("passwordType", "PasswordText");
    outProps.put("passwordCallbackRef", (CallbackHandler) callbacks -> {
      for (var cb : callbacks) {
        if (cb instanceof WSPasswordCallback pc) pc.setPassword(password);
      }
    });
    Client client = ClientProxy.getClient(port);
    client.getOutInterceptors().add(new WSS4JOutInterceptor(outProps));

    System.out.println(port.sayHello("ClientSecurise"));
    System.out.println(port.findPersonById("P-001"));
  }
}
