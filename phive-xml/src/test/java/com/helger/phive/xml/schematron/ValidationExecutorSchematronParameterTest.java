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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.Test;

import com.helger.io.resource.IReadableResource;
import com.helger.io.resource.inmemory.ReadableResourceString;
import com.helger.phive.api.EValidationType;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.api.validity.IValidityDeterminator;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.phive.xml.source.ValidationSourceXML;
import com.helger.xml.serialize.read.DOMReader;

/**
 * Test class for the phase and parameter support of class {@link ValidationExecutorSchematron}.
 *
 * @author Philip Helger
 */
public final class ValidationExecutorSchematronParameterTest
{
  // Phase "failing" activates a pattern with an assertion that always fails, phase "passing" one
  // that always passes. Without a phase, all patterns are active.
  private static final IReadableResource SCH_PHASES = new ReadableResourceString ("phases.sch",
                                                                                  "<schema xmlns='http://purl.oclc.org/dsdl/schematron' queryBinding='xslt2'>" +
                                                                                               "<phase id='failing'><active pattern='pf' /></phase>" +
                                                                                               "<phase id='passing'><active pattern='pp' /></phase>" +
                                                                                               "<pattern id='pf'><rule context='/root'><assert id='F' test='false()'>fails</assert></rule></pattern>" +
                                                                                               "<pattern id='pp'><rule context='/root'><assert id='P' test='true()'>passes</assert></rule></pattern>" +
                                                                                               "</schema>",
                                                                                  StandardCharsets.UTF_8);

  // Prebuilt XSLT that reports a failed assertion if the parameter "p" has the value "fail"
  private static final IReadableResource XSLT_PARAM = new ReadableResourceString ("param.xslt",
                                                                                  "<xsl:stylesheet version='2.0' xmlns:xsl='http://www.w3.org/1999/XSL/Transform' xmlns:svrl='http://purl.oclc.org/dsdl/svrl'>" +
                                                                                                "<xsl:param name='p' select=\"'ok'\" />" +
                                                                                                "<xsl:template match='/'>" +
                                                                                                "<svrl:schematron-output>" +
                                                                                                "<svrl:active-pattern />" +
                                                                                                "<svrl:fired-rule context='/root' />" +
                                                                                                "<xsl:if test=\"$p = 'fail'\">" +
                                                                                                "<svrl:failed-assert test='false()' location='/root'><svrl:text>Parameter is fail</svrl:text></svrl:failed-assert>" +
                                                                                                "</xsl:if>" +
                                                                                                "</svrl:schematron-output>" +
                                                                                                "</xsl:template>" +
                                                                                                "</xsl:stylesheet>",
                                                                                  StandardCharsets.UTF_8);

  @NonNull
  private static ValidationResult _validate (@NonNull final ValidationExecutorSchematron aExecutor)
  {
    final IValidationSourceXML aSource = ValidationSourceXML.create ("test", DOMReader.readXMLDOM ("<root />"));
    return aExecutor.applyValidation (aSource, IValidityDeterminator.createDefault (), Locale.ROOT);
  }

  @NonNull
  private static ValidationExecutorSchematron _createPhase (@NonNull final EValidationType eType,
                                                            @Nullable final String sPhase)
  {
    return new ValidationExecutorSchematronBuilder ().validationType (eType)
                                                      .resource (SCH_PHASES)
                                                      .cacheSchematron (false)
                                                      .phase (sPhase)
                                                      .build ();
  }

  @Test
  public void testPhase ()
  {
    for (final EValidationType eType : new EValidationType [] { EValidationType.SCHEMATRON_PURE_XPATH2,
                                                                 EValidationType.SCHEMATRON_PURE_XSLT3,
                                                                 EValidationType.SCHEMATRON_SCH_ISO_XSLT2,
                                                                 EValidationType.SCHEMATRON_SCHXSLT1_XSLT2,
                                                                 EValidationType.SCHEMATRON_SCHXSLT2_XSLT3 })
    {
      // All patterns are active
      ValidationResult aResult = _validate (_createPhase (eType, null));
      assertTrue (eType + ": " + aResult.getErrorList (), aResult.getErrorList ().containsAtLeastOneError ());

      aResult = _validate (_createPhase (eType, "failing"));
      assertTrue (eType + ": " + aResult.getErrorList (), aResult.getErrorList ().containsAtLeastOneError ());

      aResult = _validate (_createPhase (eType, "passing"));
      assertTrue (eType + ": " + aResult.getErrorList (), aResult.getErrorList ().containsNoError ());
    }
  }

  @Test
  public void testParameterXSLT ()
  {
    for (final boolean bCache : new boolean [] { false, true })
    {
      ValidationExecutorSchematron aExecutor = ValidationExecutorSchematronBuilder.xslt2 (XSLT_PARAM)
                                                                                  .cacheSchematron (bCache)
                                                                                  .build ();
      ValidationResult aResult = _validate (aExecutor);
      assertTrue (aResult.getErrorList ().toString (), aResult.getErrorList ().containsNoError ());

      aExecutor = ValidationExecutorSchematronBuilder.xslt2 (XSLT_PARAM)
                                                     .cacheSchematron (bCache)
                                                     .parameter ("p", "fail")
                                                     .build ();
      aResult = _validate (aExecutor);
      assertTrue (aResult.getErrorList ().toString (), aResult.getErrorList ().containsAtLeastOneError ());
    }
  }

  @Test
  public void testParameterSCH ()
  {
    // Parameters are passed to the compilation and the validation and must not break anything
    for (final EValidationType eType : new EValidationType [] { EValidationType.SCHEMATRON_SCH_ISO_XSLT2,
                                                                 EValidationType.SCHEMATRON_SCHXSLT1_XSLT2,
                                                                 EValidationType.SCHEMATRON_SCHXSLT2_XSLT3 })
    {
      final ValidationExecutorSchematron aExecutor = new ValidationExecutorSchematronBuilder ().validationType (eType)
                                                                                                .resource (SCH_PHASES)
                                                                                                .phase ("passing")
                                                                                                .parameter ("p",
                                                                                                            "fail")
                                                                                                .build ();
      final ValidationResult aResult = _validate (aExecutor);
      assertTrue (eType + ": " + aResult.getErrorList (), aResult.getErrorList ().containsNoError ());
    }
  }

  @Test
  public void testUnsupported ()
  {
    // No parameters for the pure engine
    try
    {
      ValidationExecutorSchematronBuilder.pureXPath2 (SCH_PHASES).parameter ("p", "v").build ();
      fail ();
    }
    catch (final IllegalStateException ex)
    {
      // expected
    }

    // No phase for prebuilt XSLTs
    try
    {
      ValidationExecutorSchematronBuilder.xslt2 (XSLT_PARAM).phase ("x").build ();
      fail ();
    }
    catch (final IllegalStateException ex)
    {
      // expected
    }

    // Reserved names
    for (final String sName : new String [] { ValidationExecutorSchematron.PARAMETER_PHASE,
                                              ValidationExecutorSchematron.PARAMETER_LANG_CODE })
      try
      {
        ValidationExecutorSchematronBuilder.xslt2 (XSLT_PARAM).parameter (sName, "v").build ();
        fail ();
      }
      catch (final IllegalArgumentException ex)
      {
        // expected
      }
  }

  @Test
  public void testCloneAndBuilderCopy ()
  {
    final ValidationExecutorSchematron aExecutor = ValidationExecutorSchematronBuilder.schIso (SCH_PHASES)
                                                                                      .phase ("passing")
                                                                                      .parameter ("p", "v")
                                                                                      .build ();
    assertEquals ("passing", aExecutor.getPhase ());
    assertTrue (aExecutor.hasParameters ());
    assertEquals ("v", aExecutor.getAllParameters ().get ("p"));

    final ValidationExecutorSchematron aClone = aExecutor.getClone ();
    assertEquals (aExecutor, aClone);
    assertEquals (aExecutor.hashCode (), aClone.hashCode ());

    final ValidationExecutorSchematron aCopy = new ValidationExecutorSchematronBuilder (aExecutor).build ();
    assertEquals ("passing", aCopy.getPhase ());
    assertEquals ("v", aCopy.getAllParameters ().get ("p"));

    final ValidationExecutorSchematron aPlain = ValidationExecutorSchematronBuilder.schIso (SCH_PHASES).build ();
    assertNull (aPlain.getPhase ());
    assertFalse (aPlain.hasParameters ());
    assertFalse (aPlain.equals (aExecutor));
  }
}
