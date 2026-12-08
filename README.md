# TP 12 : Service SOAP avec Apache CXF (JAX-WS, JAXB, WSDL, WS-Security)

**Étudiant :** Abderrahman Ghazouani. **Module :** Architecture Microservices.

## 1. Objectif

Ce TP crée un service web **SOAP** en Java avec **Apache CXF 4.0.3** (Jakarta EE). Il couvre :

- l'exposition d'un contrat **WSDL** généré automatiquement à partir d'interfaces **JAX-WS** ;
- la sérialisation d'objets Java en XML avec **JAXB** ;
- l'appel du service depuis un client Java (proxy JAX-WS) et depuis **SoapUI** ;
- la sécurisation d'un endpoint avec **WS-Security, UsernameToken** (WSS4J).

## 2. Structure du projet

```
tp12/
├── pom.xml
└── src
    ├── main/java/com/acme/cxf
    │   ├── api/HelloService.java          # Contrat JAX-WS (interface SEI)
    │   ├── impl/HelloServiceImpl.java     # Implémentation
    │   ├── model/Person.java              # Objet JAXB
    │   ├── security/UTPasswordCallback.java  # Vérifie user / mot de passe
    │   ├── Server.java                    # Endpoint public  : /services/hello
    │   ├── SecureServer.java              # Endpoint sécurisé : /services/hello-secure
    │   └── client/
    │       ├── ClientDemo.java            # Client JAX-WS simple
    │       └── SecureClientDemo.java      # Client avec UsernameToken
    └── test/java/com/acme/cxf/HelloServiceTest.java  # 6 tests JUnit 5
```

## 3. Dépendances principales (pom.xml)

| Dépendance | Rôle |
|---|---|
| `cxf-rt-frontend-jaxws` | Implémentation JAX-WS (annotations `@WebService`…) |
| `cxf-rt-transports-http` / `-http-jetty` | Transport HTTP avec un serveur Jetty embarqué |
| `cxf-rt-ws-security` | WS-Security (WSS4J) |
| `jakarta.xml.bind-api` + `jaxb-runtime` | JAXB (Java ⇄ XML) |
| `slf4j-simple` | Logs |
| `junit-jupiter` | Tests |

## 4. Étapes réalisées

### Étape 1 : le contrat JAX-WS

```java
@WebService(targetNamespace = "http://api.cxf.acme.com/")
public interface HelloService {
  @WebMethod(operationName = "SayHello") @WebResult(name = "greeting")
  String sayHello(@WebParam(name = "name") String name);

  @WebMethod(operationName = "FindPerson") @WebResult(name = "person")
  Person findPersonById(@WebParam(name = "id") String id);
}
```

### Étape 2 : le modèle JAXB

`Person` est annoté avec `@XmlRootElement(name = "Person")`, et ses getters avec `@XmlElement`. JAXB a besoin d'un **constructeur sans argument**.

### Étape 3 : l'implémentation

`HelloServiceImpl` porte `@WebService(serviceName = "HelloService", portName = "HelloServicePort", endpointInterface = "com.acme.cxf.api.HelloService")`.

### Étape 4 : publication avec `JaxWsServerFactoryBean`

```java
JaxWsServerFactoryBean f = new JaxWsServerFactoryBean();
f.setServiceClass(HelloServiceImpl.class);
f.setAddress("http://localhost:8080/services/hello");
f.create();
```

Lancer `Server.main()`, puis ouvrir **http://localhost:8080/services/hello?wsdl** (capture : WSDL importé dans SoapUI, onglet *WSDL Content*).

![Serveur CXF démarré](screenshots/00-server.jpg)

![WSDL](screenshots/01-wsdl.jpg)

### Étape 5 : lecture du WSDL

| Section | Contenu dans notre WSDL |
|---|---|
| `<wsdl:types>` | Schéma XSD : `SayHello`, `FindPerson`, et le type `person` (généré par JAXB) |
| `<wsdl:message>` | Messages d'entrée et de sortie de chaque opération |
| `<wsdl:portType>` | Interface abstraite : les opérations `SayHello` et `FindPerson` |
| `<wsdl:binding>` | Liaison SOAP 1.1, style *document/literal* |
| `<wsdl:service>` | `HelloService`, port `HelloServicePort`, adresse `http://localhost:8080/services/hello` |

### Étape 6 : tests avec SoapUI

Créer un projet SoapUI à partir du WSDL (`File > New SOAP Project`, *Initial WSDL* = l'URL `?wsdl`).

Requête **SayHello** :

```xml
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/"
                  xmlns:api="http://api.cxf.acme.com/">
  <soapenv:Header/>
  <soapenv:Body>
    <api:SayHello><name>Abderrahman</name></api:SayHello>
  </soapenv:Body>
</soapenv:Envelope>
```

La réponse attendue contient `<greeting>Bonjour, Abderrahman</greeting>`.

![SayHello](screenshots/02-sayhello.jpg)

Requête **FindPerson** :

```xml
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/"
                  xmlns:api="http://api.cxf.acme.com/">
  <soapenv:Header/>
  <soapenv:Body>
    <api:FindPerson><id>P-777</id></api:FindPerson>
  </soapenv:Body>
</soapenv:Envelope>
```

La réponse attendue est `<person><age>36</age><id>P-777</id><name>Ada Lovelace</name></person>`.

![FindPerson](screenshots/03-findperson.jpg)

### Étape 7 : client Java JAX-WS

`ClientDemo` utilise `Service.create(wsdlUrl, QName)` puis `getPort(HelloService.class)`. CXF génère un **proxy dynamique**, qui transforme chaque appel Java en message SOAP.

Sortie console :

```
Bonjour, ClientJava
Ada Lovelace
```

![ClientDemo](screenshots/04-client.jpg)

### Étape 8 : WS-Security (UsernameToken)

`SecureServer` publie `/services/hello-secure` avec un intercepteur entrant :

```java
Map<String,Object> in = new HashMap<>();
in.put(ConfigurationConstants.ACTION, ConfigurationConstants.USERNAME_TOKEN);
in.put(ConfigurationConstants.PASSWORD_TYPE, WSConstants.PW_TEXT);
in.put(ConfigurationConstants.PW_CALLBACK_REF, new UTPasswordCallback(Map.of("student","secret123")));
f.getInInterceptors().add(new WSS4JInInterceptor(in));
```

- **Sans en-tête de sécurité**, la réponse est un `soap:Fault` (`wsse:SecurityError`, « A security error was encountered when verifying the message »).
- **Avec un UsernameToken valide**, la réponse est normale.

En-tête à ajouter dans SoapUI (ou bien : *Auth > Basic* + *WSS-PasswordType = PasswordText*) :

```xml
<soapenv:Header>
  <wsse:Security soapenv:mustUnderstand="1"
     xmlns:wsse="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd">
    <wsse:UsernameToken>
      <wsse:Username>student</wsse:Username>
      <wsse:Password Type="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-username-token-profile-1.0#PasswordText">secret123</wsse:Password>
    </wsse:UsernameToken>
  </wsse:Security>
</soapenv:Header>
```

![Sans token](screenshots/05-secure-fault.jpg)
![Avec token](screenshots/06-secure-ok.jpg)

`SecureClientDemo` fait la même chose en Java avec `JaxWsProxyFactoryBean` et un `WSS4JOutInterceptor`.

### Étape 9 : tests automatisés

`HelloServiceTest` publie les deux endpoints sur le port 9095 et vérifie six cas :

1. le WSDL contient bien `types`, `message`, `portType`, `binding` et `service` ;
2. `SayHello` renvoie `Bonjour, …` ;
3. `FindPerson` renvoie un objet `Person` désérialisé par JAXB ;
4. l'endpoint sécurisé avec un bon token répond correctement ;
5. l'endpoint sécurisé sans token renvoie une `SOAPFaultException` ;
6. l'endpoint sécurisé avec un mauvais mot de passe renvoie une `SOAPFaultException`.

Commande : `mvn test`, ou le bouton ▶ à côté de la classe dans IntelliJ.

![Tests](screenshots/07-tests.jpg)

## 5. Résumé pour le QCM

- **SOAP** est un protocole d'échange de messages **XML**. Un message est une *Envelope*, qui contient un *Header* optionnel (sécurité, transactions…) et un *Body* (les données ou un *Fault*). SOAP est indépendant du transport, mais on l'utilise presque toujours sur HTTP POST.
- **WSDL** est le contrat du service, au format XML. Ses sections sont types (XSD), message, portType (opérations), binding (protocole et style) et service (adresse du port).
- **JAX-WS** est l'API Java pour les services SOAP :
  - `@WebService` déclare un service ;
  - `@WebMethod` déclare une opération ;
  - `@WebParam` et `@WebResult` nomment les éléments XML ;
  - le SEI est l'interface qui sert de contrat.
- **JAXB** fait la conversion Java ⇄ XML (marshalling et unmarshalling). Il s'appuie sur `@XmlRootElement`, `@XmlElement` et un constructeur sans argument.
- **Apache CXF** est le framework qui implémente JAX-WS.
  - Serveur : `JaxWsServerFactoryBean`.
  - Client : `JaxWsProxyFactoryBean` ou `Service.create`.
  - Le WSDL est servi automatiquement sur `?wsdl`.
  - Les intercepteurs In et Out traitent les messages.
- Il y a deux approches de développement. **Code-first** : on écrit le Java, et le WSDL est généré (c'est le cas de ce TP). **Contract-first** : on écrit d'abord le WSDL, puis on génère le code avec `wsdl2java`.
- **Style document/literal** : le Body contient un document XML validé par le XSD. C'est le style recommandé (WS-I Basic Profile).
- **WS-Security** sécurise au niveau du message, pas du transport. On peut utiliser un UsernameToken (en texte clair `PasswordText` ou haché `PasswordDigest`), une signature XML ou un chiffrement XML. CXF s'appuie sur **WSS4J**, avec `WSS4JInInterceptor` côté serveur, `WSS4JOutInterceptor` côté client et un `CallbackHandler` qui fournit le mot de passe.
- En cas d'erreur, le service renvoie un **SOAP Fault** (`faultcode`, `faultstring`). En Java, il se manifeste par une `SOAPFaultException`.
- **SoapUI** est l'outil de test SOAP : il importe un WSDL et génère les requêtes.
- **UDDI** est un annuaire de services web (rarement utilisé aujourd'hui).
- **SOAP ou REST ?** SOAP impose un contrat strict, du XML uniquement, et offre des standards WS-* (sécurité, transactions). REST est plus léger, s'appuie sur les ressources et les verbes HTTP, et accepte JSON.
