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
package com.helger.phive.xml.partial;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.jspecify.annotations.NonNull;
import org.junit.Test;

import com.helger.collection.commons.CommonsHashMap;
import com.helger.collection.commons.ICommonsMap;
import com.helger.diagnostics.error.level.EErrorLevel;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.io.resource.ClassPathResource;
import com.helger.phive.api.execute.ValidationExecutionManager;
import com.helger.phive.api.executorset.IValidationExecutorSet;
import com.helger.phive.api.executorset.ValidationExecutorSet;
import com.helger.phive.api.executorset.status.ValidationExecutorSetStatus;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.api.validity.IValidityDeterminator;
import com.helger.phive.xml.executorset.VesXmlBuilder;
import com.helger.phive.xml.partial.PartialContext.PartialContextBuilder;
import com.helger.phive.xml.prerequisite.XPathPrerequisite;
import com.helger.phive.xml.schematron.CustomErrorDetails;
import com.helger.phive.xml.schematron.ValidationExecutorSchematron;
import com.helger.phive.xml.schematron.ValidationExecutorSchematronBuilder;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.phive.xml.source.ValidationSourceXML;
import com.helger.xml.namespace.MapBasedNamespaceContext;
import com.helger.xml.serialize.read.DOMReader;

/**
 * Test class for class {@link ValidationExecutorPartial}.
 *
 * @author Philip Helger
 */
public final class ValidationExecutorPartialTest
{
  private static final String ENV_START = "<env:Envelope xmlns:env='urn:test:envelope' xmlns:inv='urn:test:invoice'>" +
                                          "<env:Header><env:Type>invoice</env:Type></env:Header>";
  private static final String ENV_END = "</env:Envelope>";
  private static final String VALID_INVOICE = "<inv:Invoice><inv:ID>INV-001</inv:ID><inv:IssueDate>2026-01-15</inv:IssueDate></inv:Invoice>";
  // Missing IssueDate
  private static final String INVALID_INVOICE = "<inv:Invoice><inv:ID>INV-002</inv:ID></inv:Invoice>";

  private static final String PREREQUISITE = "/env:Envelope/env:Header/env:Type = 'invoice'";
  private static final String ORDER_ENVELOPE = "<env:Envelope xmlns:env='urn:test:envelope'><env:Header><env:Type>order</env:Type></env:Header></env:Envelope>";
  private static final MapBasedNamespaceContext NSCTX = new MapBasedNamespaceContext ().addMapping ("env",
                                                                                                    "urn:test:envelope")
                                                                                       .addMapping ("inv",
                                                                                                    "urn:test:invoice");

  @NonNull
  private static PartialContextBuilder _ctx ()
  {
    return PartialContext.builder ().xpath ("/env:Envelope/inv:Invoice", NSCTX);
  }

  @NonNull
  private static ValidationExecutorSchematron _createSchematron ()
  {
    // The Schematron uses the absolute context "/inv:Invoice"
    return ValidationExecutorSchematronBuilder.schIso (new ClassPathResource ("test-schematron/check-invoice.sch"))
                                              .build ();
  }

  @NonNull
  private static ValidationResult _validate (@NonNull final ValidationExecutorPartial aVE, @NonNull final String sXML)
  {
    final IValidationSourceXML aSource = ValidationSourceXML.create (null, DOMReader.readXMLDOM (sXML));
    return aVE.applyValidation (aSource, IValidityDeterminator.createDefault (), null);
  }

  @Test
  public void testSinglePart ()
  {
    final ValidationExecutorPartial aVE = ValidationExecutorPartial.create (_createSchematron (),
                                                                            _ctx ().exactNodeCount (1).build ());
    // The validation artefact is the one of the wrapped executor
    assertEquals (aVE.getWrappedExecutor ().getValidationArtefact (), aVE.getValidationArtefact ());

    ValidationResult aResult = _validate (aVE, ENV_START + VALID_INVOICE + ENV_END);
    assertTrue (aResult.getErrorList ().toString (), aResult.getErrorList ().isEmpty ());
    assertTrue (aResult.getValidity ().isValid ());

    aResult = _validate (aVE, ENV_START + INVALID_INVOICE + ENV_END);
    assertEquals (aResult.getErrorList ().toString (), 1, aResult.getErrorList ().size ());
    assertTrue (aResult.getErrorList ().getFirstOrNull ().getErrorText (null).contains ("IssueDate"));
    assertTrue (aResult.getValidity ().isInvalid ());

    // Mandatory part is missing
    aResult = _validate (aVE, ENV_START + ENV_END);
    assertEquals (1, aResult.getErrorList ().size ());
    assertTrue (aResult.getErrorList ().getFirstOrNull ().getErrorText (null).contains ("minimum number"));
  }

  @Test
  public void testMultipleParts ()
  {
    final ValidationExecutorPartial aVE = ValidationExecutorPartial.create (_createSchematron (),
                                                                            _ctx ().build ());
    // Each part is validated on its own
    ValidationResult aResult = _validate (aVE, ENV_START + VALID_INVOICE + VALID_INVOICE + ENV_END);
    assertTrue (aResult.getErrorList ().toString (), aResult.getErrorList ().isEmpty ());

    aResult = _validate (aVE, ENV_START + VALID_INVOICE + INVALID_INVOICE + INVALID_INVOICE + ENV_END);
    assertEquals (aResult.getErrorList ().toString (), 2, aResult.getErrorList ().size ());

    // No part and no constraint - nothing to validate
    aResult = _validate (aVE, ENV_START + ENV_END);
    assertTrue (aResult.getErrorList ().isEmpty ());
  }

  @Test
  public void testPrerequisite ()
  {
    final ValidationExecutorPartial aVE = new ValidationExecutorPartial (_createSchematron (),
                                                                         _ctx ().exactNodeCount (1).build (),
                                                                         new XPathPrerequisite (PREREQUISITE, NSCTX));
    assertEquals (PREREQUISITE, aVE.getPrerequisite ().getXPath ());
    // A copy is stored
    assertEquals (NSCTX, aVE.getPrerequisite ().getNamespaceContext ());
    assertNotSame (NSCTX, aVE.getPrerequisite ().getNamespaceContext ());

    ValidationResult aResult = _validate (aVE, ENV_START + INVALID_INVOICE + ENV_END);
    assertFalse (aResult.getValidity ().isSkipped ());
    assertEquals (1, aResult.getErrorList ().size ());

    // Prerequisite not fulfilled - not applicable, even though the mandatory part is missing
    aResult = _validate (aVE, ORDER_ENVELOPE);
    assertTrue (aResult.getValidity ().isNotApplicable ());
    assertTrue (aResult.getErrorList ().isEmpty ());
  }

  @Test (expected = IllegalArgumentException.class)
  public void testInvalidPrerequisite ()
  {
    new ValidationExecutorPartial (_createSchematron (), _ctx ().build (), new XPathPrerequisite ("/env:Envelope/[", NSCTX));
  }

  @Test
  public void testEqualsAndVariants ()
  {
    final ValidationExecutorPartial aVE = ValidationExecutorPartial.create (_createSchematron (),
                                                                            _ctx ().exactNodeCount (1).build ());
    final ValidationExecutorPartial aVE2 = ValidationExecutorPartial.create (_createSchematron (),
                                                                             _ctx ().exactNodeCount (1).build ());
    assertEquals (aVE, aVE2);
    assertEquals (aVE.hashCode (), aVE2.hashCode ());

    // The partial context and the prerequisite are part of equals
    assertNotEquals (aVE, ValidationExecutorPartial.create (_createSchematron (), _ctx ().build ()));
    assertNotEquals (aVE,
                     new ValidationExecutorPartial (_createSchematron (),
                                                    _ctx ().exactNodeCount (1).build (),
                                                    new XPathPrerequisite (PREREQUISITE, NSCTX)));

    // Immutable variants
    assertSame (aVE, aVE.getWithStopValidationOnError (aVE.isStopValidationOnError ()));
    final ValidationExecutorPartial aVE3 = aVE.getWithStopValidationOnError (!aVE.isStopValidationOnError ());
    assertNotSame (aVE, aVE3);
    assertEquals (!aVE.isStopValidationOnError (), aVE3.isStopValidationOnError ());
    assertSame (aVE.getPartialContext (), aVE3.getPartialContext ());
  }

  @Test
  public void testVesXmlBuilder () throws Exception
  {
    final IValidationExecutorSet <IValidationSourceXML> aBaseVES = ValidationExecutorSet.create (DVRCoordinate.create ("com.helger.test",
                                                                                                                       "invoice",
                                                                                                                       "1.0.0"),
                                                                                                 "Invoice",
                                                                                                 ValidationExecutorSetStatus.createValidNow (),
                                                                                                 _createSchematron ());
    final IValidationExecutorSet <IValidationSourceXML> aVES = VesXmlBuilder.builder ()
                                                                            .vesID (DVRCoordinate.create ("com.helger.test",
                                                                                                          "envelope-invoice",
                                                                                                          "1.0.0"))
                                                                            .displayName ("Enveloped Invoice")
                                                                            .notDeprecated ()
                                                                            .addPartialVES (aBaseVES,
                                                                                            _ctx ().exactNodeCount (1).build (),
                                                                                            null)
                                                                            .createVES ();
    assertNotNull (aVES);
    assertEquals (1, aVES.executors ().size ());

    ValidationResultList aResults = ValidationExecutionManager.executeValidation (IValidityDeterminator.createDefault (),
                                                                                  aVES,
                                                                                  ValidationSourceXML.create (null,
                                                                                                              DOMReader.readXMLDOM (ENV_START +
                                                                                                                                    VALID_INVOICE +
                                                                                                                                    ENV_END)));
    assertTrue (aResults.getAllErrors ().toString (), aResults.containsNoError ());

    aResults = ValidationExecutionManager.executeValidation (IValidityDeterminator.createDefault (),
                                                             aVES,
                                                             ValidationSourceXML.create (null,
                                                                                         DOMReader.readXMLDOM (ENV_START +
                                                                                                               INVALID_INVOICE +
                                                                                                               ENV_END)));
    final ErrorList aErrors = aResults.getAllErrors ();
    assertEquals (aErrors.toString (), 1, aErrors.size ());
  }

  @Test
  public void testVesXmlBuilderCustomErrorLevelsOnPartial () throws Exception
  {
    // A base VES that contains a Schematron wrapped in a partial executor
    final IValidationExecutorSet <IValidationSourceXML> aInnerVES = ValidationExecutorSet.create (DVRCoordinate.create ("com.helger.test",
                                                                                                                        "invoice",
                                                                                                                        "1.0.0"),
                                                                                                  "Invoice",
                                                                                                  ValidationExecutorSetStatus.createValidNow (),
                                                                                                  _createSchematron ());
    final IValidationExecutorSet <IValidationSourceXML> aBaseVES = VesXmlBuilder.builder ()
                                                                                .vesID (DVRCoordinate.create ("com.helger.test",
                                                                                                              "envelope-invoice",
                                                                                                              "1.0.0"))
                                                                                .displayName ("Enveloped Invoice")
                                                                                .notDeprecated ()
                                                                                .addPartialVES (aInnerVES,
                                                                                                _ctx ().exactNodeCount (1)
                                                                                                       .build (),
                                                                                                null)
                                                                                .createVES ();

    // Derive it and downgrade the error to a warning
    final ICommonsMap <String, CustomErrorDetails> aCustomErrorLevels = new CommonsHashMap <> ();
    aCustomErrorLevels.put ("INV-02", CustomErrorDetails.of (EErrorLevel.WARN));
    final IValidationExecutorSet <IValidationSourceXML> aVES = VesXmlBuilder.builder ()
                                                                            .vesID (DVRCoordinate.create ("com.helger.test",
                                                                                                          "envelope-invoice-derived",
                                                                                                          "1.0.0"))
                                                                            .displayName ("Enveloped Invoice derived")
                                                                            .notDeprecated ()
                                                                            .basedOn (aBaseVES, aCustomErrorLevels)
                                                                            .createVES ();
    final ValidationResultList aResults = ValidationExecutionManager.executeValidation (IValidityDeterminator.createDefault (),
                                                                                        aVES,
                                                                                        ValidationSourceXML.create (null,
                                                                                                                    DOMReader.readXMLDOM (ENV_START +
                                                                                                                                          INVALID_INVOICE +
                                                                                                                                          ENV_END)));
    // Previously the custom error levels were not applied to wrapped Schematrons
    assertTrue (aResults.getAllErrors ().toString (), aResults.containsNoError ());
    assertEquals (1, aResults.getAllCount (x -> x.getErrorLevel ().equals (EErrorLevel.WARN)));

    // The base VES is unchanged
    final ValidationResultList aBaseResults = ValidationExecutionManager.executeValidation (IValidityDeterminator.createDefault (),
                                                                                            aBaseVES,
                                                                                            ValidationSourceXML.create (null,
                                                                                                                        DOMReader.readXMLDOM (ENV_START +
                                                                                                                                              INVALID_INVOICE +
                                                                                                                                              ENV_END)));
    assertEquals (1, aBaseResults.getAllErrors ().size ());
  }
}
