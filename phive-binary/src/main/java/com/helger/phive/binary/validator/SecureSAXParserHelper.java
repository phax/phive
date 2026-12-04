/*
 * Copyright (C) 2024-2026 Philip Helger (www.helger.com)
 * philip[at]helger[dot]com
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.helger.phive.binary.validator;

import java.io.IOException;
import java.io.InputStream;

import javax.xml.XMLConstants;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;

import org.jspecify.annotations.NonNull;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.XMLReader;
import org.xml.sax.helpers.DefaultHandler;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.io.nonblocking.NonBlockingByteArrayInputStream;

/**
 * Creates SAX parsers for untrusted content: secure processing is enabled, and no external DTD,
 * external entity or XInclude is ever read.
 *
 * @author Philip Helger
 * @since 13.0.2
 */
@Immutable
final class SecureSAXParserHelper
{
  private SecureSAXParserHelper ()
  {}

  @NonNull
  private static SAXParser _createParser () throws ParserConfigurationException, SAXException
  {
    // A new factory per parse - factories are not guaranteed to be thread-safe
    final SAXParserFactory aFactory = SAXParserFactory.newInstance ();
    aFactory.setNamespaceAware (true);
    aFactory.setValidating (false);
    aFactory.setXIncludeAware (false);
    aFactory.setFeature (XMLConstants.FEATURE_SECURE_PROCESSING, true);
    aFactory.setFeature ("http://xml.org/sax/features/external-general-entities", false);
    aFactory.setFeature ("http://xml.org/sax/features/external-parameter-entities", false);
    aFactory.setFeature ("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
    final SAXParser ret = aFactory.newSAXParser ();
    ret.setProperty (XMLConstants.ACCESS_EXTERNAL_DTD, "");
    ret.setProperty (XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
    return ret;
  }

  /**
   * Parse the provided content. Any fatal error (e.g. a document that is not well-formed) is
   * thrown.
   *
   * @param aIS
   *        The content to parse. It is not closed. May not be <code>null</code>.
   * @param aHandler
   *        The handler for the content, DTD and error events. Entities are never resolved. May not
   *        be <code>null</code>.
   * @throws IOException
   *         on read error
   * @throws SAXException
   *         if the content is not well-formed
   * @throws ParserConfigurationException
   *         if the JDK parser does not support a security setting
   */
  static void parse (@NonNull final InputStream aIS,
                     @NonNull final DefaultHandler aHandler) throws IOException,
                                                             SAXException,
                                                             ParserConfigurationException
  {
    // Use the reader directly: SAXParser.parse (InputSource, DefaultHandler) would replace the
    // entity resolver with the handler
    final XMLReader aReader = _createParser ().getXMLReader ();
    aReader.setContentHandler (aHandler);
    aReader.setDTDHandler (aHandler);
    aReader.setErrorHandler (aHandler);
    // Never resolve anything external, even if a feature is ignored by the parser
    aReader.setEntityResolver ( (sPublicID,
                                 sSystemID) -> new InputSource (new NonBlockingByteArrayInputStream (new byte [0])));
    aReader.parse (new InputSource (aIS));
  }
}
