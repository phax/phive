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
package com.helger.phive.xml.xsd;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpression;
import javax.xml.xpath.XPathExpressionException;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

import com.helger.xml.namespace.MapBasedNamespaceContext;
import com.helger.xml.serialize.read.DOMReader;
import com.helger.xml.xpath.XPathHelper;

/**
 * Test class for class {@link XSDPartialContext}.
 *
 * @author Philip Helger
 */
public final class XSDPartialContextTest
{
  private static final String XPATH = "/root/child";
  private static final MapBasedNamespaceContext NSCTX = new MapBasedNamespaceContext ().addMapping ("a", "urn:a");
  private static final Document DOC = DOMReader.readXMLDOM ("<root><child /><child /><a:child xmlns:a='urn:a' /></root>");

  @Test
  public void testBuilderMinimal ()
  {
    final XSDPartialContext aCtx = XSDPartialContext.builder ().xpath (XPATH, null).build ();
    assertNotNull (aCtx);
    assertEquals (XPATH, aCtx.getXPath ());
    assertNull (aCtx.getNamespaceContext ());
    assertFalse (aCtx.hasMinNodeCount ());
    assertFalse (aCtx.hasMaxNodeCount ());
  }

  @Test
  public void testBuilderNodeCounts ()
  {
    XSDPartialContext aCtx = XSDPartialContext.builder ().xpath (XPATH, null).minNodeCount (1).maxNodeCount (3).build ();
    assertTrue (aCtx.hasMinNodeCount ());
    assertEquals (1, aCtx.getMinNodeCount ());
    assertTrue (aCtx.hasMaxNodeCount ());
    assertEquals (3, aCtx.getMaxNodeCount ());

    aCtx = XSDPartialContext.builder ().xpath (XPATH, null).minNodeCount (2).build ();
    assertEquals (2, aCtx.getMinNodeCount ());
    assertFalse (aCtx.hasMaxNodeCount ());

    aCtx = XSDPartialContext.builder ().xpath (XPATH, null).exactNodeCount (0).build ();
    assertEquals (0, aCtx.getMinNodeCount ());
    assertEquals (0, aCtx.getMaxNodeCount ());

    aCtx = XSDPartialContext.builder ().xpath (XPATH, null).noNodeCountConstraint ().build ();
    assertFalse (aCtx.hasMinNodeCount ());
    assertFalse (aCtx.hasMaxNodeCount ());
  }

  @Test
  public void testEvaluate () throws XPathExpressionException
  {
    XSDPartialContext aCtx = XSDPartialContext.builder ().xpath (XPATH, null).build ();
    assertEquals (2, aCtx.evaluateNodeSet (DOC).getLength ());

    // With namespace context
    aCtx = XSDPartialContext.builder ().xpath ("/root/a:child", NSCTX).exactNodeCount (1).build ();
    assertSame (NSCTX, aCtx.getNamespaceContext ());
    assertEquals (1, aCtx.evaluateNodeSet (DOC).getLength ());
  }

  @Test
  @SuppressWarnings ("removal")
  public void testGetXPathExpression () throws XPathExpressionException
  {
    // A new expression is compiled on every call
    final XSDPartialContext aCtx = XSDPartialContext.builder ().xpath ("/root/a:child", NSCTX).build ();
    final XPathExpression aXE = aCtx.getXPathExpression ();
    assertNotSame (aXE, aCtx.getXPathExpression ());
    assertEquals (1, ((NodeList) aXE.evaluate (DOC, XPathConstants.NODESET)).getLength ());
  }

  @Test (expected = IllegalArgumentException.class)
  public void testBuilderInvalidXPath ()
  {
    XSDPartialContext.builder ().xpath ("/root/[", null).build ();
  }

  @Test (expected = IllegalArgumentException.class)
  public void testBuilderUnknownPrefix ()
  {
    XSDPartialContext.builder ().xpath ("/root/b:child", NSCTX).build ();
  }

  @Test
  public void testBuilderCopy ()
  {
    final XSDPartialContext aSrc = XSDPartialContext.builder ()
                                                    .xpath (XPATH, NSCTX)
                                                    .minNodeCount (1)
                                                    .maxNodeCount (5)
                                                    .build ();
    final XSDPartialContext aCopy = XSDPartialContext.builder (aSrc).build ();
    assertEquals (XPATH, aCopy.getXPath ());
    assertSame (NSCTX, aCopy.getNamespaceContext ());
    assertEquals (1, aCopy.getMinNodeCount ());
    assertEquals (5, aCopy.getMaxNodeCount ());

    // Modify only the maximum
    final XSDPartialContext aModified = XSDPartialContext.builder (aSrc).maxNodeCount ((Integer) null).build ();
    assertEquals (1, aModified.getMinNodeCount ());
    assertFalse (aModified.hasMaxNodeCount ());
  }

  @Test
  @SuppressWarnings ("removal")
  public void testPrecompiledXPathExpression () throws XPathExpressionException
  {
    final XPath aXPath = XPathHelper.createNewXPath ();
    final XPathExpression aXE = XPathHelper.createNewXPathExpression (aXPath, XPATH);

    XSDPartialContext aCtx = XSDPartialContext.builder ().xpathExpression (aXE).exactNodeCount (2).build ();
    assertSame (aXE, aCtx.getXPathExpression ());
    assertNull (aCtx.getXPath ());
    assertEquals (2, aCtx.evaluateNodeSet (DOC).getLength ());

    // Copy keeps the pre-compiled expression
    assertSame (aXE, XSDPartialContext.builder (aCtx).build ().getXPathExpression ());

    // Compiled from an XPath object
    aCtx = XSDPartialContext.builder ().xpathExpression (aXPath, XPATH).build ();
    assertNotNull (aCtx.getXPathExpression ());
    assertEquals (2, aCtx.evaluateNodeSet (DOC).getLength ());

    // Setting an XPath String replaces the pre-compiled expression
    aCtx = XSDPartialContext.builder (aCtx).xpath ("/root/a:child", NSCTX).build ();
    assertEquals (1, aCtx.evaluateNodeSet (DOC).getLength ());
  }

  @Test (expected = IllegalArgumentException.class)
  @SuppressWarnings ("removal")
  public void testBuilderInvalidPrecompiledXPath ()
  {
    XSDPartialContext.builder ().xpathExpression (XPathHelper.createNewXPath (), "/root/[");
  }

  @Test (expected = IllegalStateException.class)
  public void testBuilderMissingXPath ()
  {
    XSDPartialContext.builder ().exactNodeCount (1).build ();
  }

  @Test (expected = IllegalStateException.class)
  public void testBuilderNegativeMinNodeCount ()
  {
    XSDPartialContext.builder ().xpath (XPATH, null).minNodeCount (-1).build ();
  }

  @Test (expected = IllegalStateException.class)
  public void testBuilderNegativeMaxNodeCount ()
  {
    XSDPartialContext.builder ().xpath (XPATH, null).maxNodeCount (-1).build ();
  }

  @Test (expected = IllegalStateException.class)
  public void testBuilderMinGreaterMax ()
  {
    XSDPartialContext.builder ().xpath (XPATH, null).minNodeCount (3).maxNodeCount (2).build ();
  }
}
