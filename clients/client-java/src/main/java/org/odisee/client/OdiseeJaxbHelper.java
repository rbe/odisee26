/*
 * odisee-client-java
 * odisee-client-java
 * Copyright (C) 2011-2013 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Alle Rechte vorbehalten. Nutzung unterliegt Lizenzbedingungen.
 * All rights reserved. Use is subject to license terms.
 *
 * rbe, 14.01.13 12:36
 */

package org.odisee.client;

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import jakarta.xml.bind.Marshaller;
import jakarta.xml.bind.Unmarshaller;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.Writer;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class OdiseeJaxbHelper {

  /** A JAXBContext is thread-safe and costly to build. One per package is kept. */
  private static final Map<String, JAXBContext> CONTEXTS = new ConcurrentHashMap<>();

  private OdiseeJaxbHelper() {
    throw new AssertionError();
  }

  static JAXBContext contextOf(final Class<?> clazz) throws JAXBException {
    final String packageName = clazz.getPackage().getName();
    JAXBContext context = CONTEXTS.get(packageName);
    if (context == null) {
      context = JAXBContext.newInstance(packageName);
      CONTEXTS.put(packageName, context);
    }
    return context;
  }

  @SuppressWarnings({"unchecked"})
  public static <T> T unmarshal(final Class<T> clazz, final File file) {
    T odisee;
    try {
      JAXBContext jaxbContext = contextOf(clazz);
      // create an Unmarshaller
      Unmarshaller unmarshaller = jaxbContext.createUnmarshaller();
      // unmarshal an instance document into a tree of Java content
      // objects composed of classes from the package.
      odisee = (T) unmarshaller.unmarshal(new FileInputStream(file));
    } catch (JAXBException | IOException e) {
      throw new OdiseeClientException(e);
    }
    return odisee;
  }

  public static <T> void marshal(
      final Class<T> clazz, final T objectToMarshal, final Writer writer) {
    try {
      JAXBContext jaxbContext = contextOf(clazz);
      // create a Marshaller and do marshal
      Marshaller marshaller = jaxbContext.createMarshaller();
      marshaller.setProperty(Marshaller.JAXB_FORMATTED_OUTPUT, Boolean.TRUE);
      marshaller.marshal(objectToMarshal, writer);
      writer.flush();
    } catch (JAXBException | IOException e) {
      throw new OdiseeClientException(e);
    }
  }

  public static <T> void marshal(
      final Class<T> clazz, final T objectToMarshal, final OutputStream stream) {
    try {
      JAXBContext jaxbContext = contextOf(clazz);
      // create a Marshaller and do marshal
      Marshaller marshaller = jaxbContext.createMarshaller();
      marshaller.setProperty(Marshaller.JAXB_FORMATTED_OUTPUT, Boolean.TRUE);
      marshaller.marshal(objectToMarshal, stream);
    } catch (JAXBException e) {
      throw new OdiseeClientException(e);
    }
  }

  public static <T> void marshal(final Class<T> clazz, final T objectToMarshal, final File file) {
    try {
      JAXBContext jaxbContext = contextOf(clazz);
      // create a Marshaller and do marshal
      Marshaller marshaller = jaxbContext.createMarshaller();
      marshaller.setProperty(Marshaller.JAXB_FORMATTED_OUTPUT, Boolean.TRUE);
      marshaller.marshal(objectToMarshal, new FileOutputStream(file));
    } catch (JAXBException | FileNotFoundException e) {
      throw new OdiseeClientException(e);
    }
  }
}
