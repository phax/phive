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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import javax.xml.xpath.XPathExpressionException;

import org.junit.Test;
import org.w3c.dom.Document;

import com.helger.xml.namespace.MapBasedNamespaceContext;
import com.helger.xml.serialize.read.DOMReader;

/**
 * Test class for class {@link PartialContext}.
 *
 * @author Philip Helger
 */
public final class PartialContextTest
{
  private static final String XPATH = "/root/child";
  private static final MapBasedNamespaceContext NSCTX = new MapBasedNamespaceContext ().addMapping ("a", "urn:a");
  private static final Document DOC = DOMReader.readXMLDOM ("<root><child /><child /><a:child xmlns:a='urn:a' /></root>");

  @Test
  public void testBuilderMinimal ()
  {
    final PartialContext aCtx = PartialContext.builder ().xpath (XPATH, null).build ();
    assertNotNull (aCtx);
    assertEquals (XPATH, aCtx.getXPath ());
    assertNull (aCtx.getNamespaceContext ());
    assertFalse (aCtx.hasMinNodeCount ());
    assertFalse (aCtx.hasMaxNodeCount ());
  }

  @Test
  public void testBuilderNodeCounts ()
  {
    PartialContext aCtx = PartialContext.builder ().xpath (XPATH, null).minNodeCount (1).maxNodeCount (3).build ();
    assertTrue (aCtx.hasMinNodeCount ());
    assertEquals (1, aCtx.getMinNodeCount ());
    assertTrue (aCtx.hasMaxNodeCount ());
    assertEquals (3, aCtx.getMaxNodeCount ());

    aCtx = PartialContext.builder ().xpath (XPATH, null).minNodeCount (2).build ();
    assertEquals (2, aCtx.getMinNodeCount ());
    assertFalse (aCtx.hasMaxNodeCount ());

    aCtx = PartialContext.builder ().xpath (XPATH, null).exactNodeCount (0).build ();
    assertEquals (0, aCtx.getMinNodeCount ());
    assertEquals (0, aCtx.getMaxNodeCount ());

    aCtx = PartialContext.builder ().xpath (XPATH, null).noNodeCountConstraint ().build ();
    assertFalse (aCtx.hasMinNodeCount ());
    assertFalse (aCtx.hasMaxNodeCount ());
  }

  @Test
  public void testEvaluate () throws XPathExpressionException
  {
    PartialContext aCtx = PartialContext.builder ().xpath (XPATH, null).build ();
    assertEquals (2, aCtx.evaluateNodeSet (DOC).getLength ());

    // With namespace context
    aCtx = PartialContext.builder ().xpath ("/root/a:child", NSCTX).exactNodeCount (1).build ();
    // A copy is stored
    assertEquals (NSCTX, aCtx.getNamespaceContext ());
    assertEquals (1, aCtx.evaluateNodeSet (DOC).getLength ());
  }

  @Test (expected = IllegalArgumentException.class)
  public void testBuilderInvalidXPath ()
  {
    PartialContext.builder ().xpath ("/root/[", null).build ();
  }

  @Test (expected = IllegalArgumentException.class)
  public void testBuilderUnknownPrefix ()
  {
    PartialContext.builder ().xpath ("/root/b:child", NSCTX).build ();
  }

  @Test
  public void testBuilderCopy ()
  {
    final PartialContext aSrc = PartialContext.builder ()
                                                    .xpath (XPATH, NSCTX)
                                                    .minNodeCount (1)
                                                    .maxNodeCount (5)
                                                    .build ();
    final PartialContext aCopy = PartialContext.builder (aSrc).build ();
    assertEquals (XPATH, aCopy.getXPath ());
    assertEquals (NSCTX, aCopy.getNamespaceContext ());
    assertEquals (aSrc, aCopy);
    assertEquals (aSrc.hashCode (), aCopy.hashCode ());
    assertEquals (1, aCopy.getMinNodeCount ());
    assertEquals (5, aCopy.getMaxNodeCount ());

    // Modify only the maximum
    final PartialContext aModified = PartialContext.builder (aSrc).maxNodeCount ((Integer) null).build ();
    assertEquals (1, aModified.getMinNodeCount ());
    assertFalse (aModified.hasMaxNodeCount ());
  }

  @Test (expected = IllegalStateException.class)
  public void testBuilderMissingXPath ()
  {
    PartialContext.builder ().exactNodeCount (1).build ();
  }

  @Test (expected = IllegalStateException.class)
  public void testBuilderNegativeMinNodeCount ()
  {
    PartialContext.builder ().xpath (XPATH, null).minNodeCount (-1).build ();
  }

  @Test (expected = IllegalStateException.class)
  public void testBuilderNegativeMaxNodeCount ()
  {
    PartialContext.builder ().xpath (XPATH, null).maxNodeCount (-1).build ();
  }

  @Test (expected = IllegalStateException.class)
  public void testBuilderMinGreaterMax ()
  {
    PartialContext.builder ().xpath (XPATH, null).minNodeCount (3).maxNodeCount (2).build ();
  }
}
