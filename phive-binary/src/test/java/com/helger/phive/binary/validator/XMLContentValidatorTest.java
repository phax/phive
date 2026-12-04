/*
 * Copyright (C) 2024-2026 Philip Helger (www.helger.com)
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
package com.helger.phive.binary.validator;

import static com.helger.phive.binary.mock.MockBinaryContent.ascii;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.helger.io.resource.inmemory.ReadableResourceByteArray;

/**
 * Test class for class {@link XMLContentValidator}.
 *
 * @author Philip Helger
 */
public final class XMLContentValidatorTest
{
  private static final XMLContentValidator CV = new XMLContentValidator ();

  @Test
  public void testExternalDTDIsNotLoaded ()
  {
    // The DTD is not loaded - otherwise this would fail (no such host) or take long
    assertTrue (CV.isValidContent (ascii ("<?xml version=\"1.0\"?><!DOCTYPE a SYSTEM \"http://does-not-exist.invalid/a.dtd\"><a/>")));
  }

  @Test
  public void testExternalEntityIsNotResolved ()
  {
    // External general entities are not resolved; the reference is skipped
    assertTrue (CV.isValidContent (ascii ("<?xml version=\"1.0\"?><!DOCTYPE a [<!ENTITY x SYSTEM \"http://does-not-exist.invalid/x\">]><a>&x;</a>")));
  }

  @Test
  public void testEntityExpansionIsLimited ()
  {
    // "Billion laughs" - refused by the secure processing limits
    final StringBuilder aSB = new StringBuilder ("<?xml version=\"1.0\"?><!DOCTYPE a [<!ENTITY e0 \"lol\">");
    for (int i = 1; i <= 10; ++i)
      aSB.append ("<!ENTITY e").append (i).append (" \"").append (("&e" + (i - 1) + ";").repeat (10)).append ("\">");
    aSB.append ("]><a>&e10;</a>");
    assertFalse (CV.isValidContent (ascii (aSB.toString ())));
  }

  @Test
  public void testStream ()
  {
    assertTrue (CV.isValidContent (new ReadableResourceByteArray (ascii ("<a/>"))));
    assertFalse (CV.isValidContent (new ReadableResourceByteArray (ascii ("<a>"))));
    assertFalse (CV.isValidContent (new ReadableResourceByteArray (new byte [0])));
  }
}
