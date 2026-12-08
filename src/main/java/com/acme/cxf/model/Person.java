package com.acme.cxf.model;

import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;

/**
 * Modele JAXB : JAXB convertit cet objet Java en XML (marshal) et inversement (unmarshal).
 * Le type XSD "person" apparait automatiquement dans la section <types> du WSDL.
 */
@XmlRootElement(name = "Person")
public class Person {
  private String id;
  private String name;
  private int age;

  public Person() {} // requis par JAXB

  public Person(String id, String name, int age) {
    this.id = id; this.name = name; this.age = age;
  }

  @XmlElement public String getId() { return id; }
  public void setId(String id) { this.id = id; }

  @XmlElement public String getName() { return name; }
  public void setName(String name) { this.name = name; }

  @XmlElement public int getAge() { return age; }
  public void setAge(int age) { this.age = age; }

  @Override
  public String toString() { return "Person{id=" + id + ", name=" + name + ", age=" + age + "}"; }
}
