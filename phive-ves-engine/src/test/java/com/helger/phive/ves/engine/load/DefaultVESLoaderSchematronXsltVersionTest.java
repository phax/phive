/*
 * Copyright (C) 2023-2026 Philip Helger (www.helger.com)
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
package com.helger.phive.ves.engine.load;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.Test;

import com.helger.base.string.StringReplace;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diagnostics.error.list.IErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.repo.ERepoDeletable;
import com.helger.diver.repo.ERepoWritable;
import com.helger.diver.repo.RepoStorageContentByteArray;
import com.helger.diver.repo.RepoStorageKeyOfArtefact;
import com.helger.diver.repo.impl.RepoStorageInMemory;
import com.helger.phive.api.EValidationType;
import com.helger.phive.api.execute.ValidationContext;
import com.helger.phive.api.executor.IValidationExecutor;
import com.helger.phive.ves.v10.VesResourceType;
import com.helger.phive.ves.v10.VesSchematronType;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.phive.xml.source.ValidationSourceXML;
import com.helger.xml.serialize.read.DOMReader;

/**
 * Test class for class {@link DefaultVESLoaderSchematron} with the XSLT version of prebuilt XSLTs
 * (resource type <code>xslt</code>).
 *
 * @author Philip Helger
 */
public final class DefaultVESLoaderSchematronXsltVersionTest
{
  private static final String GROUP_ID = "com.helger.phive.test";

  @NonNull
  private static String _createXslt (@Nullable final String sVersion)
  {
    return "<xsl:stylesheet" +
           (sVersion == null ? "" : " version='" + sVersion + "'") +
           " xmlns:xsl='http://www.w3.org/1999/XSL/Transform' xmlns:svrl='http://purl.oclc.org/dsdl/svrl'>" +
           "<xsl:template match='/'>" +
           "<svrl:schematron-output>" +
           "<svrl:active-pattern />" +
           "<svrl:fired-rule context='/root' />" +
           "<xsl:if test='not(/root/@ok)'>" +
           "<svrl:failed-assert id='OK-01' test='@ok' location='/root'><svrl:text>Attribute ok is missing</svrl:text></svrl:failed-assert>" +
           "</xsl:if>" +
           "</svrl:schematron-output>" +
           "</xsl:template>" +
           "</xsl:stylesheet>";
  }

  @Nullable
  private static IValidationExecutor <IValidationSourceXML> _load (@NonNull final String sArtifactID,
                                                                   @NonNull final String sContent,
                                                                   @Nullable final String sXsltProcessor,
                                                                   @NonNull final ErrorList aErrorList)
  {
    final RepoStorageInMemory aRepo = RepoStorageInMemory.createDefault ("test",
                                                                         ERepoWritable.WITH_WRITE,
                                                                         ERepoDeletable.WITHOUT_DELETE);
    assertTrue (aRepo.write (RepoStorageKeyOfArtefact.of (DVRCoordinate.parseOrNull (GROUP_ID +
                                                                                     ":" +
                                                                                     sArtifactID +
                                                                                     ":1.0"),
                                                          DefaultVESLoaderSchematron.FILE_EXT_XSLT),
                             RepoStorageContentByteArray.of (sContent.getBytes (StandardCharsets.UTF_8))).isSuccess ());

    final VesResourceType aResource = new VesResourceType ();
    aResource.setGroupId (GROUP_ID);
    aResource.setArtifactId (sArtifactID);
    aResource.setVersion ("1.0");
    aResource.setType (DefaultVESLoaderSchematron.RESOURCE_TYPE_XSLT);

    final VesSchematronType aSCH = new VesSchematronType ();
    aSCH.setResource (aResource);
    aSCH.setXsltProcessor (sXsltProcessor);

    final ICommonsList <IValidationExecutor <IValidationSourceXML>> ret = new DefaultVESLoaderSchematron ().loadSchematrons (aRepo,
                                                                                                                             new CommonsArrayList <> (aSCH),
                                                                                                                             null,
                                                                                                                             aErrorList,
                                                                                                                             (aCoord,
                                                                                                                              sFileExt) -> aRepo.read (RepoStorageKeyOfArtefact.of (aCoord,
                                                                                                                                                                                    sFileExt)));
    return ret.isEmpty () ? null : ret.getFirstOrNull ();
  }

  @NonNull
  private static IErrorList _validate (@NonNull final IValidationExecutor <IValidationSourceXML> aExecutor)
  {
    final IValidationSourceXML aSource = ValidationSourceXML.create ("test", DOMReader.readXMLDOM ("<root />"));
    return aExecutor.applyValidation (aSource, ValidationContext.createDefault (Locale.ROOT)).getErrorList ();
  }

  @Test
  public void testDeclaredVersion ()
  {
    for (final String sXsltProcessor : new String [] { null, "saxon", "phoxtrot" })
      for (final String [] aPair : new String [] [] { { "1.0", EValidationType.SCHEMATRON_XSLT1.getID () },
                                                      { "2.0", EValidationType.SCHEMATRON_XSLT2.getID () },
                                                      { "3.0", EValidationType.SCHEMATRON_XSLT3.getID () },
                                                      // The version is a decimal number
                                                      { "2", EValidationType.SCHEMATRON_XSLT2.getID () } })
      {
        final String sCtx = aPair[0] + " on " + sXsltProcessor;
        final ErrorList aErrorList = new ErrorList ();
        // The Schematron cache uses the resource ID, so every content needs its own coordinate
        final IValidationExecutor <IValidationSourceXML> aExecutor = _load ("xslt-version-" +
                                                                            StringReplace.replaceAll (aPair[0], '.', '-'),
                                                                            _createXslt (aPair[0]),
                                                                            sXsltProcessor,
                                                                            aErrorList);
        assertNotNull (sCtx + ": " + aErrorList, aExecutor);
        assertTrue (sCtx + ": " + aErrorList, aErrorList.isEmpty ());
        assertEquals (sCtx, aPair[1], aExecutor.getValidationArtefact ().getValidationType ().getID ());

        // The stylesheet runs
        final IErrorList aErrors = _validate (aExecutor);
        assertEquals (sCtx + ": " + aErrors, 1, aErrors.size ());
        assertEquals (sCtx + ": " + aErrors, "OK-01", aErrors.getFirstOrNull ().getErrorID ());
      }
  }

  @Test
  public void testPackage ()
  {
    // An XSLT 3.0 package instead of a stylesheet - a package must declare the unnamed mode
    final String sPackage = _createXslt ("3.0").replace ("<xsl:stylesheet", "<xsl:package")
                                               .replace ("<xsl:template match='/'>",
                                                         "<xsl:mode /><xsl:template match='/'>")
                                               .replace ("</xsl:stylesheet>", "</xsl:package>");
    for (final String sXsltProcessor : new String [] { "saxon", "phoxtrot" })
    {
      final ErrorList aErrorList = new ErrorList ();
      final IValidationExecutor <IValidationSourceXML> aExecutor = _load ("xslt-version-package-" + sXsltProcessor,
                                                                          sPackage,
                                                                          sXsltProcessor,
                                                                          aErrorList);
      assertNotNull (sXsltProcessor + ": " + aErrorList, aExecutor);
      assertTrue (sXsltProcessor + ": " + aErrorList, aErrorList.isEmpty ());
      assertEquals (sXsltProcessor,
                    EValidationType.SCHEMATRON_XSLT3,
                    aExecutor.getValidationArtefact ().getValidationType ());

      // The package runs
      final IErrorList aErrors = _validate (aExecutor);
      assertEquals (sXsltProcessor + ": " + aErrors, 1, aErrors.size ());
      assertEquals (sXsltProcessor + ": " + aErrors, "OK-01", aErrors.getFirstOrNull ().getErrorID ());
    }
  }

  @Test
  public void testInvalidVersion ()
  {
    ErrorList aErrorList = new ErrorList ();
    assertNull (_load ("xslt-version-none", _createXslt (null), null, aErrorList));
    assertTrue (aErrorList.toString (), aErrorList.toString ().contains ("declares no XSLT version"));

    aErrorList = new ErrorList ();
    assertNull (_load ("xslt-version-4", _createXslt ("4.0"), null, aErrorList));
    assertTrue (aErrorList.toString (), aErrorList.toString ().contains ("unsupported XSLT version '4.0'"));

    aErrorList = new ErrorList ();
    assertNull (_load ("xslt-version-noxml", "no XML", null, aErrorList));
    assertTrue (aErrorList.toString (), aErrorList.toString ().contains ("declares no XSLT version or cannot be read"));
  }
}
