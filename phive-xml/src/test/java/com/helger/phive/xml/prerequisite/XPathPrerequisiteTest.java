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
package com.helger.phive.xml.prerequisite;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import javax.xml.xpath.XPathExpressionException;

import org.junit.Test;
import org.w3c.dom.Document;

import com.helger.unittest.support.TestHelper;
import com.helger.xml.namespace.MapBasedNamespaceContext;
import com.helger.xml.serialize.read.DOMReader;

/**
 * Test class for class {@link XPathPrerequisite}.
 *
 * @author Philip Helger
 */
public final class XPathPrerequisiteTest
{
  private static final MapBasedNamespaceContext NSCTX = new MapBasedNamespaceContext ().addMapping ("a", "urn:a");

  @Test
  public void testBasic () throws XPathExpressionException
  {
    final Document aDoc = DOMReader.readXMLDOM ("<root xmlns='urn:a'><child /></root>");

    final XPathPrerequisite aPR = new XPathPrerequisite ("/a:root", NSCTX);
    assertEquals ("/a:root", aPR.getXPath ());
    // A copy is stored and returned
    assertEquals (NSCTX, aPR.getNamespaceContext ());
    assertNotSame (NSCTX, aPR.getNamespaceContext ());

    assertTrue (aPR.isFulfilled (aDoc));
    // Always evaluated on the owner document
    assertTrue (aPR.isFulfilled (aDoc.getDocumentElement ().getFirstChild ()));
    assertFalse (new XPathPrerequisite ("/a:other", NSCTX).isFulfilled (aDoc));

    TestHelper.testDefaultImplementationWithEqualContentObject (aPR, new XPathPrerequisite ("/a:root", NSCTX));
    TestHelper.testDefaultImplementationWithDifferentContentObject (aPR,
                                                                    new XPathPrerequisite ("/a:root/a:child", NSCTX));
    TestHelper.testDefaultImplementationWithDifferentContentObject (aPR,
                                                                    new XPathPrerequisite ("/a:root",
                                                                                           new MapBasedNamespaceContext ().addMapping ("a",
                                                                                                                                       "urn:b")));
  }

  @Test
  public void testCreateOrNull ()
  {
    assertNull (XPathPrerequisite.createOrNull (null, NSCTX));
    assertNull (XPathPrerequisite.createOrNull ("", NSCTX));
    assertEquals ("/a:root", XPathPrerequisite.createOrNull ("/a:root", NSCTX).getXPath ());
  }

  @Test (expected = IllegalArgumentException.class)
  public void testInvalidXPath ()
  {
    new XPathPrerequisite ("/a:root/[", NSCTX);
  }

  @Test (expected = IllegalArgumentException.class)
  public void testUnmappedPrefix ()
  {
    new XPathPrerequisite ("/b:root", NSCTX);
  }

  @Test (expected = IllegalArgumentException.class)
  public void testPrefixWithoutNamespaceContext ()
  {
    new XPathPrerequisite ("/b:root", null);
  }
}
