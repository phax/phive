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
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.junit.Test;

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
import com.helger.phive.result.exception.PhiveRestoredException;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.phive.xml.source.ValidationSourceXML;
import com.helger.phive.xml.xsd.ValidationExecutorXSD;
import com.helger.schematron.svrl.SVRLResourceError;
import com.helger.unittest.support.TestHelper;

/**
 * Test class for class {@link PhiveJsonHelper}.
 *
 * @author Philip Helger
 */
public final class PhiveJsonHelperTest
{
  @Test
  public void testGlobalError ()
  {
    final IJsonObject aObj = new JsonObject ();
    PhiveJsonHelper.applyGlobalError (aObj, "My error", 123);
    final String sJson = aObj.getAsJsonString ();
    assertEquals ("{\"formatVersion\":\"2.0\"," +
                  "\"validity\":\"invalid\"," +
                  "\"success\":false," +
                  "\"interrupted\":false," +
                  "\"mostSevereErrorLevel\":\"ERROR\"," +
                  "\"results\":[{\"validity\":\"invalid\",\"artifactType\":\"input-parameter\",\"artifactPath\":\"none\",\"items\":[{\"errorLevel\":\"ERROR\",\"errorText\":\"My error\"}],\"durationMS\":123}]," +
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
    PhiveJsonHelper.applyValidationResultList (aObj, aVES, aVRL, aDisplayLocale);
    final String sJson = aObj.getAsJsonString ();
    assertEquals ("{\"formatVersion\":\"2.0\"," +
                  "\"validationDateTime\":\"" +
                  PDTWebDateHelper.getAsStringXSD (aVRL.getValidationDateTime ()) +
                  "\",\"ves\":{\"vesid\":\"group:art:1\",\"name\":\"name\",\"deprecated\":false,\"status\":{\"lastModification\":\"" +
                  PDTWebDateHelper.getAsStringXSD (aNow) +
                  "\",\"type\":\"valid\"}}," +
                  // No result at all is not a success
                  "\"validity\":\"unclear\"," +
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

    // To JSON - with the content of the validation source, so that it can be restored
    final Locale aDisplayLocale = Locale.US;
    final IJsonObject aObj = PhiveJsonCodec.getAsJson (new PhiveResultCreator ().ves (aVES)
                                                                                .includeValidationSourcePayload (true)
                                                                                .create (aVRL, aDisplayLocale));

    // And back
    final IValidationExecutorSet <IValidationSourceXML> aVES2 = PhiveJsonHelper.getAsVES (aRegistry, aObj);
    assertNotNull (aVES2);
    assertSame (aVES, aVES2);

    final ValidationResultList aVRL2 = PhiveJsonHelper.getAsValidationResultList (aObj);
    assertNotNull (aVRL2);
    // direct equals doesn't work, because of the restored exception
    assertEquals (aVRL.size (), aVRL2.size ());
    assertEquals (1, aVRL.size ());
    assertEquals (aVRL.get (0).getErrorList ().size (), aVRL2.get (0).getErrorList ().size ());

    // The validation source was restored from the payload
    assertNotNull (aVRL2.getValidationSource ());

    // and forth
    final IJsonObject aObj2 = PhiveJsonCodec.getAsJson (new PhiveResultCreator ().ves (aVES2)
                                                                                 .includeValidationSourcePayload (true)
                                                                                 .create (aVRL2, aDisplayLocale));

    assertEquals (aObj.getAsJsonString (JsonWriterSettings.DEFAULT_SETTINGS_FORMATTED),
                  aObj2.getAsJsonString (JsonWriterSettings.DEFAULT_SETTINGS_FORMATTED));
    TestHelper.testDefaultImplementationWithEqualContentObject (aObj, aObj2);
  }

  @Test
  public void testValidationResultsWithoutItems () throws DVRVersionException
  {
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");
    final ValidationExecutorSet <IValidationSourceXML> aVES = new ValidationExecutorSet <> (aVESID,
                                                                                            "name",
                                                                                            ValidationExecutorSetStatus.createValidNow ());
    aVES.addExecutor (ValidationExecutorXSD.create (new ClassPathResource ("test/schema1.xsd")));
    final ValidationResultList aVRL = ValidationExecutionManager.executeValidation (aVES,
                                                                                    ValidationSourceXML.create (new ClassPathResource ("test/schema1.xml")));
    final IJsonObject aObj = new JsonObject ();
    PhiveJsonHelper.applyValidationResultList (aObj, aVES, aVRL, Locale.US);
    // By default the source is described without its content
    assertTrue (aObj.getAsObject (CPhiveResult.VALIDATION_SOURCE).containsKey (CPhiveResult.SOURCE_TYPE_ID));
    assertFalse (aObj.getAsObject (CPhiveResult.VALIDATION_SOURCE).containsKey (CPhiveResult.PAYLOAD_BASE64));

    // Remove the items of the result
    aObj.getAsArray (CPhiveResult.RESULTS).getObjectAtIndex (0).removeKey (CPhiveResult.ITEMS);

    // Previously a NullPointerException
    final ValidationResultList aVRL2 = PhiveJsonHelper.getAsValidationResultList (aObj);
    assertNotNull (aVRL2);
    assertEquals (1, aVRL2.size ());
    assertTrue (aVRL2.get (0).getErrorList ().isEmpty ());
  }

  @Test
  public void testException ()
  {
    final Exception ex = new IllegalArgumentException ("bla foo");

    // to Json
    final IJsonObject aObj = PhiveJsonCodec.getAsJson (PhiveResultCreator.createException (ex));
    assertNotNull (aObj);
    assertEquals ("java.lang.IllegalArgumentException", aObj.getAsString (CPhiveResult.EXCEPTION_CLASS));
  }

  @Test
  public void testError ()
  {
    final IError aError = SingleError.builderError ()
                                     .errorID ("id1")
                                     .errorText ("fla")
                                     .errorLocation (new SimpleLocation ("res12", 3, 4))
                                     .build ();
    final IJsonObject aJson = PhiveJsonHelper.getJsonError (aError, Locale.US);
    assertNotNull (aJson);

    final IError aError2 = PhiveJsonHelper.getAsIError (aJson);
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
    final IJsonObject aJson = PhiveJsonHelper.getJsonError (aError, Locale.US);
    assertNotNull (aJson);

    // And back
    final IError aError2 = PhiveJsonHelper.getAsIError (aJson);
    assertNotNull (aError2);

    // And forth
    final IJsonObject aJson2 = PhiveJsonHelper.getJsonError (aError2, Locale.US);
    assertNotNull (aJson2);

    TestHelper.testDefaultImplementationWithEqualContentObject (aJson, aJson2);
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
    final IJsonObject aJson = PhiveJsonHelper.getJsonError (aError, Locale.US);
    assertNotNull (aJson);

    // And back
    final IError aError2 = PhiveJsonHelper.getAsIError (aJson);
    assertNotNull (aError2);

    // And forth
    final IJsonObject aJson2 = PhiveJsonHelper.getJsonError (aError2, Locale.US);
    assertNotNull (aJson2);

    TestHelper.testDefaultImplementationWithEqualContentObject (aJson, aJson2);
    // The objects differ, because of the different exception types
    assertTrue (aError2.getLinkedException () instanceof PhiveRestoredException);
    if (false)
      TestHelper.testDefaultImplementationWithEqualContentObject (aError, aError2);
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

    final IJsonObject aObj = new JsonObject ();
    PhiveJsonHelper.applyValidationResultList (aObj, null, aVRL, Locale.US);
    assertEquals (eExpected, PhiveJsonHelper.getAsValidationResultList (aObj).getOverallValidity ());

    final IJsonObject aObjV1 = new JsonObject ();
    PhiveJsonHelper.applyValidationResultListV1 (aObjV1, null, aVRL, Locale.US);
    assertEquals (eExpected, PhiveJsonHelper.getAsValidationResultList (aObjV1).getOverallValidity ());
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
