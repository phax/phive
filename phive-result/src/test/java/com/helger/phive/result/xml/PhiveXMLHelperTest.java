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
package com.helger.phive.result.xml;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Locale;
import javax.xml.transform.dom.DOMSource;

import org.jspecify.annotations.NonNull;
import org.junit.Test;
import org.w3c.dom.Document;

import com.helger.base.location.SimpleLocation;
import com.helger.datetime.helper.PDTFactory;
import com.helger.datetime.web.PDTWebDateHelper;
import com.helger.diagnostics.error.IError;
import com.helger.diagnostics.error.SingleError;
import com.helger.diagnostics.error.level.EErrorLevel;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diagnostics.error.text.ConstantHasErrorText;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.api.version.DVRVersionException;
import com.helger.io.resource.ClassPathResource;
import com.helger.phive.api.EValidationType;
import com.helger.phive.api.artefact.ValidationArtefact;
import com.helger.phive.api.execute.ValidationExecutionManager;
import com.helger.phive.api.executorset.IValidationExecutorSet;
import com.helger.phive.api.executorset.ValidationExecutorSet;
import com.helger.phive.api.executorset.ValidationExecutorSetRegistry;
import com.helger.phive.api.executorset.status.ValidationExecutorSetStatus;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.api.result.ValidationSourceDocument;
import com.helger.phive.api.validity.EExtendedValidity;
import com.helger.phive.result.CPhiveResult;
import com.helger.phive.result.PhiveResultCreator;
import com.helger.phive.result.exception.PhiveRestoredException;
import com.helger.phive.result.json.PhiveJsonCodec;
import com.helger.phive.result.model.PhiveResult;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.phive.xml.source.ValidationSourceXML;
import com.helger.phive.xml.xsd.ValidationExecutorXSD;
import com.helger.schematron.svrl.SVRLResourceError;
import com.helger.unittest.support.TestHelper;
import com.helger.xml.microdom.IMicroElement;
import com.helger.xml.microdom.MicroElement;
import com.helger.xml.microdom.serialize.MicroWriter;
import com.helger.xml.schema.XMLSchemaCache;
import com.helger.xml.schema.XMLSchemaValidationHelper;
import com.helger.xml.serialize.read.DOMReader;
import com.helger.xml.serialize.write.EXMLSerializeIndent;
import com.helger.xml.serialize.write.XMLWriterSettings;

/**
 * Test class for class {@link PhiveXMLHelper}.
 *
 * @author Philip Helger
 */
public final class PhiveXMLHelperTest
{
  private static void _assertValidXSD (@NonNull final IMicroElement aElement)
  {
    final ErrorList aErrors = new ErrorList ();
    final Document aDoc = DOMReader.readXMLDOM (MicroWriter.getNodeAsString (aElement));
    assertNotNull (aDoc);
    XMLSchemaValidationHelper.validate (XMLSchemaCache.getInstance ()
                                                      .getSchema (new ClassPathResource (CPhiveResult.XSD_PATH)),
                                        new DOMSource (aDoc),
                                        aErrors,
                                        Locale.ROOT);
    assertTrue (aErrors.toString (), aErrors.containsNoError ());
  }

  @Test
  public void testGlobalError ()
  {
    final IMicroElement aObj = new MicroElement (CPhiveResult.XML_NAMESPACE_URI, CPhiveResult.XML_ROOT_ELEMENT);
    PhiveXMLHelper.applyGlobalError (aObj, "My error", 123);
    final String sXML = MicroWriter.getNodeAsString (aObj,
                                                     new XMLWriterSettings ().setIndent (EXMLSerializeIndent.NONE));
    assertEquals ("<validationResult xmlns=\"" +
                  CPhiveResult.XML_NAMESPACE_URI +
                  "\">" +
                  "<formatVersion>2.0</formatVersion>" +
                  "<validity>invalid</validity>" +
                  "<success>false</success>" +
                  "<interrupted>false</interrupted>" +
                  "<mostSevereErrorLevel>ERROR</mostSevereErrorLevel>" +
                  "<result>" +
                  "<validity>invalid</validity>" +
                  "<artifactType>input-parameter</artifactType>" +
                  "<artifactPath>none</artifactPath>" +
                  "<item><errorLevel>ERROR</errorLevel><errorText>My error</errorText></item>" +
                  "<durationMS>123</durationMS>" +
                  "</result>" +
                  "<durationMS>123</durationMS></validationResult>",
                  sXML);
    _assertValidXSD (aObj);
  }

  @Test
  public void testValidationResults () throws DVRVersionException
  {
    final Locale aDisplayLocale = Locale.US;
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");

    final OffsetDateTime aNow = PDTFactory.getCurrentOffsetDateTimeMillisOnly ();
    final IValidationExecutorSet <?> aVES = new ValidationExecutorSet <> (aVESID,
                                                                          "name",
                                                                          ValidationExecutorSetStatus.createValidAt (aNow));
    final ValidationResultList aVRL = ValidationResultList.createNoSource ()
                                                          .setValidationDuration (Duration.ofMillis (123));
    final IMicroElement aObj = PhiveXMLHelper.getAsXML (aVES, aVRL, aDisplayLocale);
    final String sXML = MicroWriter.getNodeAsString (aObj,
                                                     new XMLWriterSettings ().setIndent (EXMLSerializeIndent.NONE));
    assertEquals ("<validationResult xmlns=\"" +
                  CPhiveResult.XML_NAMESPACE_URI +
                  "\">" +
                  "<formatVersion>2.0</formatVersion>" +
                  "<validationDateTime>" +
                  PDTWebDateHelper.getAsStringXSD (aVRL.getValidationDateTime ()) +
                  "</validationDateTime>" +
                  "<ves><vesid>group:art:1</vesid>" +
                  "<name>name</name>" +
                  "<deprecated>false</deprecated>" +
                  "<status>" +
                  "<lastModification>" +
                  PDTWebDateHelper.getAsStringXSD (aNow) +
                  "</lastModification>" +
                  "<type>valid</type>" +
                  "</status></ves>" +
                  // No result at all is not a success
                  "<validity>unclear</validity>" +
                  "<success>false</success>" +
                  "<interrupted>false</interrupted>" +
                  "<mostSevereErrorLevel>SUCCESS</mostSevereErrorLevel>" +
                  "<durationMS>123</durationMS>" +
                  "</validationResult>",
                  sXML);
    _assertValidXSD (aObj);
  }

  @Test
  public void testValidationResultsBackAndForth () throws DVRVersionException
  {
    // Register
    final ValidationExecutorSetRegistry <IValidationSourceXML> aRegistry = new ValidationExecutorSetRegistry <> ();
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");
    final ValidationExecutorSet <IValidationSourceXML> aVES = new ValidationExecutorSet <> (aVESID,
                                                                                            "name",
                                                                                            ValidationExecutorSetStatus.createValidNow ());
    aVES.addExecutor (ValidationExecutorXSD.create (new ClassPathResource ("test/schema1.xsd")));
    aRegistry.registerValidationExecutorSet (aVES);

    // Validate
    final ValidationResultList aVRL = ValidationExecutionManager.executeValidation (aVES,
                                                                                    ValidationSourceXML.create (new ClassPathResource ("test/schema1.xml")));
    assertTrue (aVRL.containsAtLeastOneError ());

    // To XML - with the content of the validation source, so that it can be restored
    final Locale aDisplayLocale = Locale.US;
    final IMicroElement aObj = PhiveXMLCodec.getAsXML (new PhiveResultCreator ().ves (aVES)
                                                                                .includeValidationSourcePayload (true)
                                                                                .create (aVRL, aDisplayLocale));
    _assertValidXSD (aObj);

    // And back
    final IValidationExecutorSet <IValidationSourceXML> aVES2 = PhiveXMLHelper.getAsVES (aRegistry, aObj);
    assertNotNull (aVES2);
    assertSame (aVES, aVES2);

    final ValidationResultList aVRL2 = PhiveXMLHelper.getAsValidationResultList (aObj);
    assertNotNull (aVRL2);
    // direct equals doesn't work, because of the restored exception
    assertEquals (aVRL.size (), aVRL2.size ());
    assertEquals (1, aVRL.size ());
    assertEquals (aVRL.get (0).getErrorList ().size (), aVRL2.get (0).getErrorList ().size ());

    // The validation source was restored from the payload
    assertNotNull (aVRL2.getValidationSource ());

    // and forth
    final IMicroElement aObj2 = PhiveXMLCodec.getAsXML (new PhiveResultCreator ().ves (aVES2)
                                                                                 .includeValidationSourcePayload (true)
                                                                                 .create (aVRL2, aDisplayLocale));

    assertEquals (MicroWriter.getNodeAsString (aObj), MicroWriter.getNodeAsString (aObj2));
  }

  @Test
  public void testException ()
  {
    final Exception ex = new IllegalArgumentException ("bla foo");

    // to XML
    final IMicroElement aObj = PhiveXMLCodec.getAsXML (PhiveResultCreator.createException (ex), CPhiveResult.EXCEPTION);
    assertNotNull (aObj);
    assertEquals ("java.lang.IllegalArgumentException", PhiveXMLCodec.readException (aObj).className ());
  }

  @Test
  public void testError ()
  {
    final IError aError = SingleError.builderError ()
                                     .errorID ("id1")
                                     .errorText ("fla")
                                     .errorLocation (new SimpleLocation ("res12", 3, 4))
                                     .build ();
    final IMicroElement aXML = PhiveXMLHelper.getXMLError (aError, Locale.US);
    assertNotNull (aXML);

    final IError aError2 = PhiveXMLHelper.getAsIError (aXML);
    assertNotNull (aError2);

    TestHelper.testDefaultImplementationWithEqualContentObject (aError, aError2);
  }

  @Test
  public void testSVRLError ()
  {
    final LocalDateTime aNow = PDTFactory.getCurrentLocalDateTimeMillisOnly ();
    final IError aError = new SVRLResourceError (aNow,
                                                 EErrorLevel.ERROR,
                                                 "id2",
                                                 "field1",
                                                 new SimpleLocation ("res12", 3, 4),
                                                 new ConstantHasErrorText ("bla failed"),
                                                 null,
                                                 " my test <>");

    // To Json
    final IMicroElement aXML = PhiveXMLHelper.getXMLError (aError, Locale.US);
    assertNotNull (aXML);

    // And back
    final IError aError2 = PhiveXMLHelper.getAsIError (aXML);
    assertNotNull (aError2);

    // And forth
    final IMicroElement aXML2 = PhiveXMLHelper.getXMLError (aError2, Locale.US);
    assertNotNull (aXML2);

    assertEquals (MicroWriter.getNodeAsString (aXML), MicroWriter.getNodeAsString (aXML2));
    TestHelper.testDefaultImplementationWithEqualContentObject (aError, aError2);
  }

  @Test
  public void testSVRLErrorWithException ()
  {
    final LocalDateTime aNow = PDTFactory.getCurrentLocalDateTimeMillisOnly ();
    final IError aError = new SVRLResourceError (aNow,
                                                 EErrorLevel.ERROR,
                                                 "id2",
                                                 "field1",
                                                 new SimpleLocation ("res12", 3, 4),
                                                 new ConstantHasErrorText ("bla failed"),
                                                 new IllegalStateException ("Sthg went wrong"),
                                                 " my test <>");

    // To Json
    final IMicroElement aXML = PhiveXMLHelper.getXMLError (aError, Locale.US);
    assertNotNull (aXML);

    // And back
    final IError aError2 = PhiveXMLHelper.getAsIError (aXML);
    assertNotNull (aError2);

    // And forth
    final IMicroElement aXML2 = PhiveXMLHelper.getXMLError (aError2, Locale.US);
    assertNotNull (aXML2);

    assertEquals (MicroWriter.getNodeAsString (aXML), MicroWriter.getNodeAsString (aXML2));
    // The objects differ, because of the different exception types
    assertTrue (aError2.getLinkedException () instanceof PhiveRestoredException);
    if (false)
      TestHelper.testDefaultImplementationWithEqualContentObject (aError, aError2);
  }

  @Test
  public void testSourceDocument ()
  {
    final ValidationSourceDocument aDoc = ValidationSourceDocument.create ("<root />".getBytes (StandardCharsets.UTF_8),
                                                                           "doc.xml",
                                                                           "application/xml",
                                                                           "My document");
    final PhiveResult aResult = new PhiveResultCreator ().sourceDocument (aDoc)
                                                         .create (ValidationResultList.createNoSource (), Locale.US);
    final IMicroElement aObj = PhiveXMLCodec.getAsXML (aResult);
    _assertValidXSD (aObj);

    // And back
    final PhiveResult aResult2 = PhiveXMLCodec.read (aObj);
    assertNotNull (aResult2);
    assertEquals (aResult.sourceDocument (), aResult2.sourceDocument ());
    assertEquals ("doc.xml", aResult2.sourceDocument ().fileName ());
    assertEquals (8, aResult2.sourceDocument ().size ());
    assertEquals (aDoc.getSha256Hex (), aResult2.sourceDocument ().sha256 ());

    // The same via JSON
    assertEquals (aResult.sourceDocument (),
                  PhiveJsonCodec.read (PhiveJsonCodec.getAsJson (aResult)).sourceDocument ());
  }

  @NonNull
  private static ValidationResultList _createResultList (@NonNull final EExtendedValidity... aValidities)
  {
    final ValidationResultList ret = ValidationResultList.createNoSource ();
    for (final EExtendedValidity eValidity : aValidities)
      ret.add (new ValidationResult (new ValidationArtefact (EValidationType.XSD,
                                                             new ClassPathResource ("test/schema1.xsd")),
                                     new ErrorList (),
                                     eValidity,
                                     Duration.ofMillis (5)));
    return ret;
  }

  private static void _assertOverallValidityRestored (@NonNull final ValidationResultList aVRL)
  {
    final EExtendedValidity eExpected = aVRL.getOverallValidity ();

    final IMicroElement aObj = new MicroElement (CPhiveResult.XML_NAMESPACE_URI, CPhiveResult.XML_ROOT_ELEMENT);
    PhiveXMLHelper.applyValidationResultList (aObj, null, aVRL, Locale.US);
    assertEquals (eExpected, PhiveXMLHelper.getAsValidationResultList (aObj).getOverallValidity ());

    final IMicroElement aObjV1 = new MicroElement ("root");
    PhiveXMLHelper.applyValidationResultListV1 (aObjV1, null, aVRL, Locale.US);
    assertEquals (eExpected, PhiveXMLHelper.getAsValidationResultList (aObjV1).getOverallValidity ());
  }

  @Test
  public void testOverallValidityRestored ()
  {
    _assertOverallValidityRestored (_createResultList ());
    for (final EExtendedValidity e1 : EExtendedValidity.values ())
    {
      _assertOverallValidityRestored (_createResultList (e1));
      for (final EExtendedValidity e2 : EExtendedValidity.values ())
        _assertOverallValidityRestored (_createResultList (e1, e2));
    }
  }
}
