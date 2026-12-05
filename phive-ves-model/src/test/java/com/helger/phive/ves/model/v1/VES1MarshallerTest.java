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
package com.helger.phive.ves.model.v1;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.io.File;

import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.io.file.FileSystemIterator;
import com.helger.io.file.IFileFilter;
import com.helger.phive.ves.v10.VesType;

/**
 * Test class for class {@link VES1Marshaller}.
 *
 * @author Philip Helger
 */
public final class VES1MarshallerTest
{
  private static final Logger LOGGER = LoggerFactory.getLogger (VES1MarshallerTest.class);
  private static final String TEST_BASE_PATH = "src/test/resources/ves/v1/";

  @Test
  public void testReadGoodExamples ()
  {
    final VES1Marshaller m = new VES1Marshaller ();
    for (final File f : new FileSystemIterator (new File (TEST_BASE_PATH)).withFilter (IFileFilter.filenameEndsWith (".xml")))
    {
      LOGGER.info ("Reading " + f.getName ());
      final VesType aVES = m.read (f);
      assertNotNull (aVES);
    }
  }

  @Test
  public void testRequiresNamespacesNotAllowed ()
  {
    final String sPrefix = "<ves xmlns='urn:com:helger:phive:ves:v1.0'>" +
                           "<groupId>com.example</groupId><artifactId>a</artifactId><version>1.0</version>" +
                           "<name>Test</name>";
    final String sNamespaces = "<namespaces><namespace prefix='a' uri='urn:a' /></namespaces>";
    final String sSuffix = "<xsd><resource><groupId>com.example</groupId><artifactId>x</artifactId><version>1.0</version><type>xsd</type></resource></xsd>" +
                           "</ves>";
    final VES1Marshaller m = new VES1Marshaller ();

    // Since RC8 only partialRequires may contain namespaces
    assertNull (m.read (sPrefix +
                        "<requires><groupId>com.example</groupId><artifactId>b</artifactId><version>1.0</version>" +
                        sNamespaces +
                        "</requires>" +
                        sSuffix));
    assertNotNull (m.read (sPrefix +
                           "<requires><groupId>com.example</groupId><artifactId>b</artifactId><version>1.0</version></requires>" +
                           sSuffix));

    // Unchanged element order of partialRequires
    assertNotNull (m.read (sPrefix +
                           "<partialRequires><groupId>com.example</groupId><artifactId>c</artifactId><version>1.0</version>" +
                           sNamespaces +
                           "<output />" +
                           "<partial><xpath>/a:root</xpath></partial>" +
                           "</partialRequires>" +
                           sSuffix));
  }

  @Test
  public void testEdifactWildcard ()
  {
    final String sPrefix = "<ves xmlns='urn:com:helger:phive:ves:v1.0'>" +
                           "<groupId>com.example</groupId><artifactId>a</artifactId><version>1.0</version>" +
                           "<name>Test</name>" +
                           "<edifact><directory>D96A</directory><message>DESADV</message>";
    final String sSuffix = "</edifact></ves>";
    final VES1Marshaller m = new VES1Marshaller ();

    assertNotNull (m.read (sPrefix + sSuffix));
    // Since 1.0.0 elements of other namespaces are allowed at the end
    final VesType aVES = m.read (sPrefix +
                                 "<x:ext xmlns:x='urn:example'>any</x:ext><x:ext2 xmlns:x='urn:example' />" +
                                 sSuffix);
    assertNotNull (aVES);
    assertEquals (2, aVES.getEdifact ().getAny ().size ());
    // But not of the VES namespace
    assertNull (m.read (sPrefix + "<foo />" + sSuffix));
  }
}
