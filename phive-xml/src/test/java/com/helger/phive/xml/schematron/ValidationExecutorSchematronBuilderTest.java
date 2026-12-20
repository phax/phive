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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.helger.diagnostics.error.level.EErrorLevel;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.io.resource.ClassPathResource;
import com.helger.io.resource.IReadableResource;
import com.helger.phive.api.EValidationType;
import com.helger.phive.api.executorset.ValidationExecutorSet;
import com.helger.phive.api.executorset.status.ValidationExecutorSetStatus;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.xml.namespace.MapBasedNamespaceContext;
import com.helger.xml.serialize.read.DOMReader;

/**
 * Test class for class {@link ValidationExecutorSchematronBuilder}.
 *
 * @author Philip Helger
 */
public final class ValidationExecutorSchematronBuilderTest
{
  // Using simplelogger.properties as a dummy resource - the builder tests do not execute validation
  private static final IReadableResource RES = new ClassPathResource ("simplelogger.properties");

  @Test
  public void testMinimal ()
  {
    final ValidationExecutorSchematron aExec = new ValidationExecutorSchematronBuilder ().validationType (EValidationType.SCHEMATRON_PURE_XPATH2)
                                                                                         .resource (RES)
                                                                                         .build ();
    assertNotNull (aExec);
    assertEquals (EValidationType.SCHEMATRON_PURE_XPATH2, aExec.getValidationArtefact ().getValidationType ());
    assertEquals (RES, aExec.getValidationArtefact ().getRuleResource ());
    assertNull (aExec.getPrerequisite ());
    assertTrue (aExec.isCacheArtefact ());
  }

  @Test
  public void testFullyConfigured ()
  {
    final MapBasedNamespaceContext aNSCtx = new MapBasedNamespaceContext ();
    aNSCtx.addMapping ("test", "urn:test");

    final ValidationExecutorSchematron aExec = new ValidationExecutorSchematronBuilder ().validationType (EValidationType.SCHEMATRON_XSLT2)
                                                                                         .resource (RES)
                                                                                         .prerequisiteXPath ("/root/child")
                                                                                         .namespaceContext (aNSCtx)
                                                                                         .cacheSchematron (false)
                                                                                         .stopValidationOnError (true)
                                                                                         .customErrorDetail ("err1",
                                                                                                             CustomErrorDetails.of (EErrorLevel.WARN))
                                                                                         .build ();
    assertNotNull (aExec);
    assertEquals (EValidationType.SCHEMATRON_XSLT2, aExec.getValidationArtefact ().getValidationType ());
    assertEquals ("/root/child", aExec.getPrerequisite ().getXPath ());
    assertEquals (aNSCtx, aExec.getPrerequisite ().getNamespaceContext ());
    assertFalse (aExec.isCacheArtefact ());
    assertTrue (aExec.isStopValidationOnError ());
  }

  @Test
  public void testStaticFactoryPure ()
  {
    final ValidationExecutorSchematron aExec = ValidationExecutorSchematronBuilder.pureXPath2 (RES).build ();
    assertNotNull (aExec);
    assertEquals (EValidationType.SCHEMATRON_PURE_XPATH2, aExec.getValidationArtefact ().getValidationType ());
  }

  @Test
  public void testStaticFactorySchIso ()
  {
    final ValidationExecutorSchematron aExec = ValidationExecutorSchematronBuilder.schIso (RES).build ();
    assertNotNull (aExec);
    assertEquals (EValidationType.SCHEMATRON_SCH_ISO_XSLT2, aExec.getValidationArtefact ().getValidationType ());
  }

  @Test
  public void testStaticFactorySchXslt ()
  {
    final ValidationExecutorSchematron aExec = ValidationExecutorSchematronBuilder.schXslt1 (RES).build ();
    assertNotNull (aExec);
    assertEquals (EValidationType.SCHEMATRON_SCHXSLT1_XSLT2, aExec.getValidationArtefact ().getValidationType ());
  }

  @Test
  public void testStaticFactorySchXslt2 ()
  {
    final ValidationExecutorSchematron aExec = ValidationExecutorSchematronBuilder.schXslt2 (RES).build ();
    assertNotNull (aExec);
    assertEquals (EValidationType.SCHEMATRON_SCHXSLT2_XSLT3, aExec.getValidationArtefact ().getValidationType ());
  }

  @Test
  public void testStaticFactoryXslt ()
  {
    final ValidationExecutorSchematron aExec = ValidationExecutorSchematronBuilder.xslt2 (RES).build ();
    assertNotNull (aExec);
    assertEquals (EValidationType.SCHEMATRON_XSLT2, aExec.getValidationArtefact ().getValidationType ());
  }

  @Test
  public void testStaticFactoryOioubl ()
  {
    final ValidationExecutorSchematron aExec = ValidationExecutorSchematronBuilder.oioubl (RES).build ();
    assertNotNull (aExec);
    assertEquals (EValidationType.SCHEMATRON_OIOUBL, aExec.getValidationArtefact ().getValidationType ());
  }

  @Test
  public void testCopyConstructor ()
  {
    final ValidationExecutorSchematron aOriginal = new ValidationExecutorSchematronBuilder ().validationType (EValidationType.SCHEMATRON_PURE_XPATH2)
                                                                                             .resource (RES)
                                                                                             .prerequisiteXPath ("/test")
                                                                                             .cacheSchematron (false)
                                                                                             .customErrorDetail ("err1",
                                                                                                                 CustomErrorDetails.of (EErrorLevel.WARN))
                                                                                             .validateSVRL (true)
                                                                                             .build ();
    assertTrue (aOriginal.isValidateSVRL ());
    final ValidationExecutorSchematron aCopy = new ValidationExecutorSchematronBuilder (aOriginal).build ();
    assertNotNull (aCopy);
    assertEquals (EValidationType.SCHEMATRON_PURE_XPATH2, aCopy.getValidationArtefact ().getValidationType ());
    assertEquals ("/test", aCopy.getPrerequisite ().getXPath ());
    assertFalse (aCopy.isCacheArtefact ());
    // Previously lost when copying
    assertEquals (aOriginal.getAllCustomErrorDetails (), aCopy.getAllCustomErrorDetails ());
    assertEquals (1, aCopy.getAllCustomErrorDetails ().size ());
    assertTrue (aCopy.isValidateSVRL ());
    assertEquals (aOriginal, aCopy);
  }

  @Test
  public void testCopyConstructorKeepsNamespaceContextWithoutPrerequisite () throws Exception
  {
    final MapBasedNamespaceContext aNSCtx = new MapBasedNamespaceContext ().addMapping ("a", "urn:a");
    final ValidationExecutorSchematron aOriginal = ValidationExecutorSchematronBuilder.xslt2 (RES)
                                                                                      .namespaceContext (aNSCtx)
                                                                                      .build ();
    assertNull (aOriginal.getPrerequisite ());
    assertEquals (aNSCtx, aOriginal.getNamespaceContext ());

    // Add a prerequisite with a namespace prefix to a derived executor
    final ValidationExecutorSchematron aDerived = new ValidationExecutorSchematronBuilder (aOriginal).prerequisiteXPath ("/a:root")
                                                                                                     .build ();
    assertEquals (aNSCtx, aDerived.getNamespaceContext ());
    assertEquals (aNSCtx, aDerived.getPrerequisite ().getNamespaceContext ());
    assertTrue (aDerived.getPrerequisite ().isFulfilled (DOMReader.readXMLDOM ("<root xmlns='urn:a' />")));
    assertFalse (aDerived.getPrerequisite ().isFulfilled (DOMReader.readXMLDOM ("<root xmlns='urn:b' />")));
  }

  @Test (expected = IllegalArgumentException.class)
  public void testPrerequisiteWithUnmappedPrefix ()
  {
    ValidationExecutorSchematronBuilder.xslt2 (RES).prerequisiteXPath ("/a:root").build ();
  }

  @Test (expected = IllegalStateException.class)
  public void testBuildMissingValidationType ()
  {
    new ValidationExecutorSchematronBuilder ().resource (RES).build ();
  }

  @Test (expected = IllegalStateException.class)
  public void testBuildMissingResource ()
  {
    new ValidationExecutorSchematronBuilder ().validationType (EValidationType.SCHEMATRON_PURE_XPATH2).build ();
  }

  @Test
  public void testMultipleCustomErrorDetails ()
  {
    final ValidationExecutorSchematron aExec = ValidationExecutorSchematronBuilder.pureXPath2 (RES)
                                                                                  .customErrorDetail ("err1",
                                                                                                      CustomErrorDetails.of (EErrorLevel.WARN))
                                                                                  .customErrorDetail ("err2",
                                                                                                      new CustomErrorDetails (EErrorLevel.ERROR,
                                                                                                                              "pre-",
                                                                                                                              "-suf",
                                                                                                                              null))
                                                                                  .build ();
    assertNotNull (aExec);
  }

  @Test
  public void testDerivedVESDoesNotChangeBaseVES () throws Exception
  {
    final ValidationExecutorSchematron aExec = ValidationExecutorSchematronBuilder.pureXPath2 (RES).build ();
    assertTrue (aExec.isCacheArtefact ());

    final ValidationExecutorSet <IValidationSourceXML> aBase = ValidationExecutorSet.create (DVRCoordinate.create ("g",
                                                                                                                   "base",
                                                                                                                   "1"),
                                                                                             "Base",
                                                                                             ValidationExecutorSetStatus.createValidNow (),
                                                                                             aExec);
    final ValidationExecutorSet <IValidationSourceXML> aDerived = ValidationExecutorSet.createDerived (aBase,
                                                                                                       DVRCoordinate.create ("g",
                                                                                                                             "derived",
                                                                                                                             "1"),
                                                                                                       "Derived",
                                                                                                       ValidationExecutorSetStatus.createValidNow (),
                                                                                                       ValidationExecutorSchematronBuilder.pureXPath2 (RES)
                                                                                                                                          .build ());
    // Previously this changed the executor of the base VES as well
    aDerived.setValidationExecutorDoCache (false);
    assertFalse (((ValidationExecutorSchematron) aDerived.executors ().getFirstOrNull ()).isCacheArtefact ());
    assertTrue (((ValidationExecutorSchematron) aBase.executors ().getFirstOrNull ()).isCacheArtefact ());
    assertTrue (aExec.isCacheArtefact ());

    // Variants
    assertSame (aExec, aExec.getWithCacheArtefact (true));
    assertSame (aExec, aExec.getWithStopValidationOnError (aExec.isStopValidationOnError ()));
    assertSame (aExec, aExec.getWithCustomErrorDetails (null));
  }
}
