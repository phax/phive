/*
 * Copyright (C) 2014-2026 Philip Helger (www.helger.com)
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
package com.helger.phive.xml.schematron;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import com.helger.diagnostics.error.IError;
import com.helger.diagnostics.error.list.IErrorList;
import com.helger.io.resource.ClassPathResource;
import com.helger.io.resource.IReadableResource;
import com.helger.io.resource.inmemory.ReadableResourceString;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.api.validity.IValidityDeterminator;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.phive.xml.source.ValidationSourceXML;
import com.helger.xml.XMLHelper;
import com.helger.xml.serialize.read.DOMReader;

/**
 * Checks that every Schematron engine validates every kind of source on Saxon's native tree (TinyTree)
 * and not on the wrapped DOM, which makes rules over large documents quadratic (issue #42). The
 * Schematron reports the ID that Saxon generates for the document element: IDs of a wrapped DOM
 * start with "w", IDs of the native tree look like "d1e2".
 *
 * @author Philip Helger
 */
public final class ValidationExecutorSchematronNativeTreeTest
{
  private static final IReadableResource SCH = new ClassPathResource ("test-schematron/tree-id.sch");
  private static final String XML = "<Invoice xmlns='urn:test:invoice'><ID>INV-001</ID></Invoice>";
  private static final String WRAPPED_XML = "<Envelope><Header>some-header</Header>" +
                                            "<Invoice xmlns='urn:test:invoice'><ID>INV-001</ID></Invoice>" +
                                            "</Envelope>";

  private static void _assertNativeTree (@NonNull final ValidationExecutorSchematron aExecutor,
                                         @NonNull final IValidationSourceXML aSource)
  {
    final ValidationResult aResult = aExecutor.applyValidation (aSource,
                                                                IValidityDeterminator.createDefault (),
                                                                Locale.US);
    final IErrorList aErrors = aResult.getErrorList ();
    assertEquals ("Errors: " + aErrors, 1, aErrors.size ());
    final IError aError = aErrors.getFirstOrNull ();
    final String sID = aError.getErrorText (Locale.US);
    assertTrue (aExecutor.getValidationArtefact ().getValidationType () +
                " did not use the native Saxon tree for " +
                aSource +
                ": generated ID is '" +
                sID +
                "'",
                sID.matches ("d\\d+e\\d+"));
  }

  private static void _testAllSources (@NonNull final ValidationExecutorSchematron aExecutor)
  {
    // DOM document of the caller
    _assertNativeTree (aExecutor, ValidationSourceXML.create (null, DOMReader.readXMLDOM (XML)));
    _assertNativeTree (aExecutor, ValidationSourceXML.create ("urn:test:input", DOMReader.readXMLDOM (XML)));

    // Resource parsed by the engine
    _assertNativeTree (aExecutor,
                       ValidationSourceXML.create (new ReadableResourceString (XML, StandardCharsets.UTF_8)));

    // Partial source, e.g. the payload of an SBDH envelope
    final Document aWrapped = DOMReader.readXMLDOM (WRAPPED_XML);
    final Element aPayload = XMLHelper.getFirstChildElementOfName (aWrapped.getDocumentElement (),
                                                                   "urn:test:invoice",
                                                                   "Invoice");
    _assertNativeTree (aExecutor, ValidationSourceXML.createPartial (null, aPayload));
  }

  @Test
  public void testPureXPath ()
  {
    _testAllSources (ValidationExecutorSchematronBuilder.pureXPath2 (SCH).build ());
  }

  @Test
  public void testPureXslt ()
  {
    _testAllSources (ValidationExecutorSchematronBuilder.pureXslt3 (SCH).build ());
  }

  @Test
  public void testIsoSchematron ()
  {
    _testAllSources (ValidationExecutorSchematronBuilder.schIso (SCH).build ());
  }

  @Test
  public void testSchXslt1 ()
  {
    _testAllSources (ValidationExecutorSchematronBuilder.schXslt1 (SCH).build ());
  }

  @Test
  public void testSchXslt2 ()
  {
    _testAllSources (ValidationExecutorSchematronBuilder.schXslt2 (SCH).build ());
  }
}
