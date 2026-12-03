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
package com.helger.phive.api.result;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.Test;

/**
 * Test class for class {@link ValidationSourceDocument}.
 *
 * @author Philip Helger
 */
public final class ValidationSourceDocumentTest
{
  @Test
  public void testBasic ()
  {
    final ValidationSourceDocument aDoc = new ValidationSourceDocument ("abc".getBytes (StandardCharsets.US_ASCII),
                                                                        "a.xml",
                                                                        null);
    assertEquals (3, aDoc.getSize ());
    // Test vector from FIPS 180-2
    assertEquals ("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", aDoc.getSha256Hex ());
    assertTrue (aDoc.hasFileName ());
    assertEquals ("a.xml", aDoc.getFileName ());
    assertFalse (aDoc.hasDescription ());
  }

  @Test
  public void testEmpty ()
  {
    final ValidationSourceDocument aDoc = new ValidationSourceDocument (new byte [0], null, "Nothing");
    assertEquals (0, aDoc.getSize ());
    assertEquals ("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", aDoc.getSha256Hex ());
    assertFalse (aDoc.hasFileName ());
    assertTrue (aDoc.hasDescription ());
  }
}
