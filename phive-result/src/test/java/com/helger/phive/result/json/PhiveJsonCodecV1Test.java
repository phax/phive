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
package com.helger.phive.result.json;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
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
import com.helger.json.IJson;
import com.helger.json.IJsonObject;
import com.helger.json.JsonObject;
import com.helger.json.serialize.JsonWriterSettings;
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

/**
 * Test class for class {@link PhiveJsonCodecV1}. The expected strings are the ones of phive 12.x.
 *
 * @author Philip Helger
 */
public final class PhiveJsonCodecV1Test
{
  @Test
  public void testGlobalError ()
  {
    final IJsonObject aObj = new JsonObject ();
    PhiveJsonHelper.applyGlobalErrorV1 (aObj, "My error", 123);
    final String sJson = aObj.getAsJsonString ();
    assertEquals ("{\"success\":false," +
                  "\"interrupted\":false," +
                  "\"mostSevereErrorLevel\":\"ERROR\"," +
                  "\"results\":[{\"success\":\"FALSE\",\"validity\":\"invalid\",\"artifactType\":\"input-parameter\",\"artifactPath\":\"none\",\"items\":[{\"errorLevel\":\"ERROR\",\"errorText\":\"My error\"}],\"durationMS\":123}]," +
                  "\"durationMS\":123}",
                  sJson);
  }

  @Test
  public void testValidationResults () throws DVRVersionException
  {
    final IJsonObject aObj = new JsonObject ();
    final Locale aDisplayLocale = Locale.US;
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");

    final OffsetDateTime aNow = PDTFactory.getCurrentOffsetDateTimeMillisOnly ();
    final IValidationExecutorSet <?> aVES = new ValidationExecutorSet <> (aVESID,
                                                                          "name",
                                                                          ValidationExecutorSetStatus.createValidAt (aNow));
    final ValidationResultList aVRL = ValidationResultList.createNoSource ()
                                                          .setValidationDuration (Duration.ofMillis (123));
    PhiveJsonHelper.applyValidationResultListV1 (aObj, aVES, aVRL, aDisplayLocale);
    final String sJson = aObj.getAsJsonString ();
    assertEquals ("{\"validationDateTime\":\"" +
                  PDTWebDateHelper.getAsStringXSD (aVRL.getValidationDateTime ()) +
                  "\",\"ves\":{\"vesid\":\"group:art:1\",\"name\":\"name\",\"deprecated\":false,\"status\":{\"lastModification\":\"" +
                  PDTWebDateHelper.getAsStringXSD (aNow) +
                  "\",\"type\":\"valid\"}}," +
                  // No result at all is not a success
                  "\"success\":false," +
                  "\"interrupted\":false," +
                  "\"mostSevereErrorLevel\":\"SUCCESS\"," +
                  "\"results\":[]," +
                  "\"durationMS\":123}",
                  sJson);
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

    // To JSON - with the content of the validation source, so that it can be restored
    final Locale aDisplayLocale = Locale.US;
    final IJsonObject aObj = PhiveJsonCodecV1.getAsJson (new PhiveResultCreator ().ves (aVES)
                                                                                  .includeValidationSourcePayload (true)
                                                                                  .create (aVRL, aDisplayLocale));

    // The format version 1.0 layout
    assertFalse (aObj.containsKey (CPhiveResult.FORMAT_VERSION_NAME));
    assertFalse (aObj.containsKey (CPhiveResult.VALIDITY));
    final IJsonObject aLayer = aObj.getAsArray (CPhiveResult.RESULTS).getObjectAtIndex (0);
    assertEquals (CPhiveResult.V1_SUCCESS_FALSE, aLayer.getAsString (CPhiveResult.SUCCESS));
    final IJsonObject aItem = aLayer.getAsArray (CPhiveResult.ITEMS).getObjectAtIndex (0);
    assertTrue (aItem.containsKey (CPhiveResult.V1_ERROR_LOCATION));
    assertFalse (aItem.containsKey (CPhiveResult.ERROR_LOCATION));

    // Read as format version 1.0
    final PhiveResult aResult = PhiveJsonCodec.read (aObj);
    assertNotNull (aResult);
    assertEquals (CPhiveResult.FORMAT_VERSION_V1, aResult.formatVersion ());

    // And back
    final IValidationExecutorSet <IValidationSourceXML> aVES2 = PhiveJsonHelper.getAsVES (aRegistry, aObj);
    assertNotNull (aVES2);
    assertSame (aVES, aVES2);

    final ValidationResultList aVRL2 = PhiveJsonHelper.getAsValidationResultList (aObj);
    assertNotNull (aVRL2);
    assertEquals (1, aVRL2.size ());
    assertEquals (aVRL.get (0).getErrorList ().size (), aVRL2.get (0).getErrorList ().size ());
    // The error locations are not lost
    assertEquals (aVRL.get (0).getErrorList ().getFirstOrNull ().getErrorLocation ().getLineNumber (),
                  aVRL2.get (0).getErrorList ().getFirstOrNull ().getErrorLocation ().getLineNumber ());
    assertNotNull (aVRL2.getValidationSource ());

    // and forth
    final IJsonObject aObj2 = PhiveJsonCodecV1.getAsJson (new PhiveResultCreator ().ves (aVES2)
                                                                                   .includeValidationSourcePayload (true)
                                                                                   .create (aVRL2, aDisplayLocale));
    assertEquals (aObj.getAsJsonString (JsonWriterSettings.DEFAULT_SETTINGS_FORMATTED),
                  aObj2.getAsJsonString (JsonWriterSettings.DEFAULT_SETTINGS_FORMATTED));
  }

  @Test
  public void testItem ()
  {
    final IError aError = SingleError.builderError ()
                                     .errorID ("id1")
                                     .errorText ("fla")
                                     .errorLocation (new SimpleLocation ("res12", 3, 4))
                                     .build ();
    final IJsonObject aJson = PhiveJsonCodecV1.getAsJson (PhiveResultCreator.createItem (aError, Locale.US));
    assertEquals ("{\"errorLevel\":\"ERROR\",\"errorID\":\"id1\",\"errorLocationObj\":{\"resource\":\"res12\",\"line\":3,\"col\":4},\"errorText\":\"fla\"}",
                  aJson.getAsJsonString ());

    final PhiveResultItem aItem = PhiveJsonCodec.readItem (aJson);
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
    final IJsonObject aObj = new JsonObject ();
    PhiveJsonHelper.applyValidationResultListV1 (aObj, null, aVRL, Locale.US);
    // Layout before phive 12.0.0: the layers have no validity
    for (final IJson aLayer : aObj.getAsArray (CPhiveResult.RESULTS))
      aLayer.getAsObject ().removeKey (CPhiveResult.VALIDITY);
    return PhiveJsonHelper.getAsValidationResultList (aObj);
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
