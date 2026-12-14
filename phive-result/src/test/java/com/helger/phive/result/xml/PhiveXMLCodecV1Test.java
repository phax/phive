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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.junit.Test;

import com.helger.base.location.SimpleLocation;
import com.helger.datetime.helper.PDTFactory;
import com.helger.datetime.web.PDTWebDateHelper;
import com.helger.diagnostics.error.IError;
import com.helger.diagnostics.error.SingleError;
import com.helger.diagnostics.error.list.ErrorList;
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
import com.helger.phive.api.validity.EExtendedValidity;
import com.helger.phive.result.CPhiveResult;
import com.helger.phive.result.PhiveResultCreator;
import com.helger.phive.result.model.PhiveResult;
import com.helger.phive.result.model.PhiveResultItem;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.phive.xml.source.ValidationSourceXML;
import com.helger.phive.xml.xsd.ValidationExecutorXSD;
import com.helger.xml.microdom.IMicroElement;
import com.helger.xml.microdom.MicroElement;
import com.helger.xml.microdom.serialize.MicroWriter;
import com.helger.xml.serialize.write.EXMLSerializeIndent;
import com.helger.xml.serialize.write.XMLWriterSettings;

/**
 * Test class for class {@link PhiveXMLCodecV1}. The expected strings are the ones of phive 12.x.
 *
 * @author Philip Helger
 */
public final class PhiveXMLCodecV1Test
{
  private static String _getAsString (final IMicroElement aElement)
  {
    return MicroWriter.getNodeAsString (aElement, new XMLWriterSettings ().setIndent (EXMLSerializeIndent.NONE));
  }

  @Test
  public void testGlobalError ()
  {
    final IMicroElement aObj = new MicroElement ("root");
    PhiveXMLHelper.applyGlobalErrorV1 (aObj, "My error", 123);
    assertEquals ("<root><success>false</success>" +
                  "<interrupted>false</interrupted>" +
                  "<mostSevereErrorLevel>ERROR</mostSevereErrorLevel>" +
                  "<result>" +
                  "<success>FALSE</success>" +
                  "<validity>invalid</validity>" +
                  "<artifactType>input-parameter</artifactType>" +
                  "<artifactPath>none</artifactPath>" +
                  "<item><errorLevel>ERROR</errorLevel><errorText>My error</errorText></item>" +
                  "<durationMS>123</durationMS>" +
                  "</result>" +
                  "<durationMS>123</durationMS></root>",
                  _getAsString (aObj));
  }

  @Test
  public void testValidationResults () throws DVRVersionException
  {
    final IMicroElement aObj = new MicroElement ("root");
    final Locale aDisplayLocale = Locale.US;
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");

    final OffsetDateTime aNow = PDTFactory.getCurrentOffsetDateTimeMillisOnly ();
    final IValidationExecutorSet <?> aVES = new ValidationExecutorSet <> (aVESID,
                                                                          "name",
                                                                          ValidationExecutorSetStatus.createValidAt (aNow));
    final ValidationResultList aVRL = ValidationResultList.createNoSource ()
                                                          .setValidationDuration (Duration.ofMillis (123));
    PhiveXMLHelper.applyValidationResultListV1 (aObj, aVES, aVRL, aDisplayLocale);
    assertEquals ("<root>" +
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
                  "<success>false</success>" +
                  "<interrupted>false</interrupted>" +
                  "<mostSevereErrorLevel>SUCCESS</mostSevereErrorLevel>" +
                  "<durationMS>123</durationMS>" +
                  "</root>",
                  _getAsString (aObj));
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
    assertTrue (aVRL.get (0).getErrorList ().getFirstOrNull ().hasErrorLocation ());

    // To XML - with the content of the validation source, so that it can be restored
    final Locale aDisplayLocale = Locale.US;
    final IMicroElement aObj = PhiveXMLCodecV1.getAsXML (new PhiveResultCreator ().ves (aVES)
                                                                                  .includeValidationSourcePayload (true)
                                                                                  .create (aVRL, aDisplayLocale),
                                                         "root");

    // The format version 1.0 layout
    assertNull (aObj.getFirstChildElement (CPhiveResult.FORMAT_VERSION_NAME));
    assertNull (aObj.getFirstChildElement (CPhiveResult.VALIDITY));
    final IMicroElement eLayer = aObj.getFirstChildElement (CPhiveResult.XML_RESULT);
    assertNull (eLayer.getNamespaceURI ());
    assertEquals (CPhiveResult.V1_SUCCESS_FALSE, eLayer.getFirstChildElement (CPhiveResult.SUCCESS).getTextContent ());
    final IMicroElement eItem = eLayer.getFirstChildElement (CPhiveResult.XML_ITEM);
    assertNotNull (eItem.getFirstChildElement (CPhiveResult.V1_ERROR_LOCATION));
    assertNull (eItem.getFirstChildElement (CPhiveResult.ERROR_LOCATION));

    // Read as format version 1.0
    final PhiveResult aResult = PhiveXMLCodec.read (aObj);
    assertNotNull (aResult);
    assertEquals (CPhiveResult.FORMAT_VERSION_V1, aResult.formatVersion ());

    // And back
    final IValidationExecutorSet <IValidationSourceXML> aVES2 = PhiveXMLHelper.getAsVES (aRegistry, aObj);
    assertNotNull (aVES2);
    assertSame (aVES, aVES2);

    final ValidationResultList aVRL2 = PhiveXMLHelper.getAsValidationResultList (aObj);
    assertNotNull (aVRL2);
    assertEquals (1, aVRL2.size ());
    assertEquals (aVRL.get (0).getErrorList ().size (), aVRL2.get (0).getErrorList ().size ());
    // The error locations are not lost
    assertEquals (aVRL.get (0).getErrorList ().getFirstOrNull ().getErrorLocation ().getLineNumber (),
                  aVRL2.get (0).getErrorList ().getFirstOrNull ().getErrorLocation ().getLineNumber ());

    assertNotNull (aVRL2.getValidationSource ());

    // and forth
    final IMicroElement aObj2 = PhiveXMLCodecV1.getAsXML (new PhiveResultCreator ().ves (aVES2)
                                                                                   .includeValidationSourcePayload (true)
                                                                                   .create (aVRL2, aDisplayLocale),
                                                          "root");
    assertEquals (MicroWriter.getNodeAsString (aObj), MicroWriter.getNodeAsString (aObj2));
  }

  @Test
  public void testItem ()
  {
    final IError aError = SingleError.builderError ()
                                     .errorID ("id1")
                                     .errorText ("fla")
                                     .errorLocation (new SimpleLocation ("res12", 3, 4))
                                     .build ();
    final IMicroElement aXML = PhiveXMLCodecV1.getAsXML (PhiveResultCreator.createItem (aError, Locale.US),
                                                         CPhiveResult.XML_ITEM);
    assertEquals ("<item><errorLevel>ERROR</errorLevel><errorID>id1</errorID><errorLocationObj><resource>res12</resource><line>3</line><col>4</col></errorLocationObj><errorText>fla</errorText></item>",
                  _getAsString (aXML));

    final PhiveResultItem aItem = PhiveXMLCodec.readItem (aXML);
    assertNotNull (aItem.errorLocation ());
    assertEquals ("res12", aItem.errorLocation ().resourceID ());
    assertEquals (Integer.valueOf (3), aItem.errorLocation ().lineNumber ());
    assertEquals (Integer.valueOf (4), aItem.errorLocation ().columnNumber ());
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

  @NonNull
  private static ValidationResultList _getRestoredWithoutLayerValidity (@NonNull final ValidationResultList aVRL)
  {
    final IMicroElement aObj = new MicroElement ("root");
    PhiveXMLHelper.applyValidationResultListV1 (aObj, null, aVRL, Locale.US);
    // Layout before phive 12.0.0: the layers have no validity
    for (final IMicroElement eLayer : aObj.getAllChildElements (CPhiveResult.XML_RESULT))
      eLayer.removeChild (eLayer.getFirstChildElement (CPhiveResult.VALIDITY));
    return PhiveXMLHelper.getAsValidationResultList (aObj);
  }

  @Test
  public void testLayersWithoutValidity ()
  {
    ValidationResultList aVRL2 = _getRestoredWithoutLayerValidity (_createResultList (EExtendedValidity.VALID,
                                                                                      EExtendedValidity.INVALID,
                                                                                      EExtendedValidity.SKIPPED));
    assertEquals (3, aVRL2.size ());
    assertEquals (EExtendedValidity.VALID, aVRL2.get (0).getValidity ());
    assertEquals (EExtendedValidity.INVALID, aVRL2.get (1).getValidity ());
    assertEquals (EExtendedValidity.SKIPPED, aVRL2.get (2).getValidity ());
    assertEquals (EExtendedValidity.INVALID, aVRL2.getOverallValidity ());

    aVRL2 = _getRestoredWithoutLayerValidity (_createResultList (EExtendedValidity.VALID));
    assertEquals (1, aVRL2.size ());
    assertEquals (EExtendedValidity.VALID, aVRL2.getOverallValidity ());

    // Like in phive 12.x, an undefined layer is restored as skipped
    aVRL2 = _getRestoredWithoutLayerValidity (_createResultList (EExtendedValidity.VALID,
                                                                 EExtendedValidity.UNCLEAR));
    assertEquals (2, aVRL2.size ());
    assertEquals (EExtendedValidity.SKIPPED, aVRL2.get (1).getValidity ());
    assertEquals (EExtendedValidity.UNCLEAR, aVRL2.getOverallValidity ());
  }
}
