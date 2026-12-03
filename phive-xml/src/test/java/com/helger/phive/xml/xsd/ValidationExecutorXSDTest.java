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
package com.helger.phive.xml.xsd;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.Test;
import org.w3c.dom.Document;

import com.helger.io.resource.IReadableResource;
import com.helger.io.resource.inmemory.ReadableResourceString;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.api.validity.IValidityDeterminator;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.phive.xml.source.ValidationSourceXML;
import com.helger.xml.namespace.MapBasedNamespaceContext;
import com.helger.xml.serialize.read.DOMReader;

/**
 * Test class for class {@link ValidationExecutorXSD}.
 *
 * @author Philip Helger
 */
public final class ValidationExecutorXSDTest
{
  private static final IReadableResource XSD = new ReadableResourceString ("root.xsd",
                                                                           "<xs:schema xmlns:xs='http://www.w3.org/2001/XMLSchema' targetNamespace='urn:a' elementFormDefault='qualified'>" +
                                                                                       "<xs:element name='root' type='xs:string' />" +
                                                                                       "</xs:schema>",
                                                                           StandardCharsets.UTF_8);

  @NonNull
  private static ValidationResult _validate (@NonNull final String sXML,
                                             @Nullable final String sPrerequisiteXPath,
                                             final boolean bPartial)
  {
    final MapBasedNamespaceContext aNSCtx = new MapBasedNamespaceContext ();
    aNSCtx.addMapping ("a", "urn:a");
    aNSCtx.addMapping ("env", "urn:env");
    final ValidationExecutorXSD aExecutor = ValidationExecutorXSDBuilder.create (XSD)
                                                                        .prerequisiteXPath (sPrerequisiteXPath)
                                                                        .namespaceContext (aNSCtx)
                                                                        .build ();
    final Document aDoc = DOMReader.readXMLDOM (sXML);
    assertNotNull (aDoc);
    final IValidationSourceXML aSource = bPartial ? ValidationSourceXML.createPartial ("test",
                                                                                       aDoc.getDocumentElement ()
                                                                                           .getFirstChild ())
                                                  : ValidationSourceXML.create ("test", aDoc);
    return aExecutor.applyValidation (aSource, IValidityDeterminator.createDefault (), Locale.ROOT);
  }

  @Test
  public void testNoPrerequisite ()
  {
    final ValidationResult aResult = _validate ("<root xmlns='urn:a'>x</root>", null, false);
    assertFalse (aResult.getValidity ().isSkipped ());
    assertTrue (aResult.getErrorList ().toString (), aResult.getErrorList ().containsNoError ());
  }

  @Test
  public void testPrerequisiteFulfilled ()
  {
    final ValidationResult aResult = _validate ("<root xmlns='urn:a'>x</root>", "/a:root", false);
    assertFalse (aResult.getValidity ().isSkipped ());
    assertTrue (aResult.getErrorList ().toString (), aResult.getErrorList ().containsNoError ());
  }

  @Test
  public void testPrerequisiteFulfilledInvalidDocument ()
  {
    // Prerequisite matches, but the document is invalid
    final ValidationResult aResult = _validate ("<root xmlns='urn:a'><child /></root>", "/a:root", false);
    assertFalse (aResult.getValidity ().isSkipped ());
    assertTrue (aResult.getErrorList ().containsAtLeastOneError ());
  }

  @Test
  public void testPrerequisiteNotFulfilled ()
  {
    // Prerequisite does not match, so the invalid document is not validated
    final ValidationResult aResult = _validate ("<root xmlns='urn:a'><child /></root>", "/a:other", false);
    assertTrue (aResult.getValidity ().isNotApplicable ());
    assertTrue (aResult.getErrorList ().isEmpty ());
  }

  @Test (expected = IllegalArgumentException.class)
  public void testPrerequisiteInvalidXPath ()
  {
    // Prefix "b" is not mapped - since 13.0.0 this is detected when creating the executor
    _validate ("<root xmlns='urn:a'>x</root>", "/b:root", false);
  }

  @Test
  public void testPrerequisitePartialSource ()
  {
    // The prerequisite is evaluated on the part that is validated, not on the envelope
    final String sXML = "<env:envelope xmlns:env='urn:env'><root xmlns='urn:a'>x</root></env:envelope>";
    ValidationResult aResult = _validate (sXML, "/a:root", true);
    assertFalse (aResult.getValidity ().isSkipped ());
    assertTrue (aResult.getErrorList ().toString (), aResult.getErrorList ().containsNoError ());

    aResult = _validate (sXML, "/env:envelope", true);
    assertTrue (aResult.getValidity ().isNotApplicable ());
  }

  @Test
  public void testCloneAndBuilderCopy ()
  {
    final MapBasedNamespaceContext aNSCtx = new MapBasedNamespaceContext ();
    aNSCtx.addMapping ("a", "urn:a");
    final ValidationExecutorXSD aExecutor = ValidationExecutorXSDBuilder.create (XSD)
                                                                        .prerequisiteXPath ("/a:root")
                                                                        .namespaceContext (aNSCtx)
                                                                        .build ();
    assertEquals ("/a:root", aExecutor.getPrerequisite ().getXPath ());
    assertEquals ("urn:a", aExecutor.getPrerequisite ().getNamespaceContext ().getNamespaceURI ("a"));

    final ValidationExecutorXSD aCopy = new ValidationExecutorXSDBuilder (aExecutor).build ();
    assertEquals (aExecutor, aCopy);
    assertEquals (aExecutor.hashCode (), aCopy.hashCode ());
    assertEquals ("/a:root", aCopy.getPrerequisite ().getXPath ());
    assertEquals ("urn:a", aCopy.getPrerequisite ().getNamespaceContext ().getNamespaceURI ("a"));

    // Immutable variants
    assertSame (aExecutor, aExecutor.getWithStopValidationOnError (aExecutor.isStopValidationOnError ()));
    final ValidationExecutorXSD aNoStop = aExecutor.getWithStopValidationOnError (false);
    assertFalse (aNoStop.isStopValidationOnError ());
    assertTrue (aExecutor.isStopValidationOnError ());
    assertSame (aExecutor.getPrerequisite (), aNoStop.getPrerequisite ());

    // Without prerequisite
    final ValidationExecutorXSD aPlain = ValidationExecutorXSDBuilder.create (XSD).build ();
    assertNull (aPlain.getPrerequisite ());
    assertFalse (aPlain.equals (aExecutor));
  }
}
