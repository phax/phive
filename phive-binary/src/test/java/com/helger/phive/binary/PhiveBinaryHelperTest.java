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
package com.helger.phive.binary;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Test class for class {@link PhiveBinaryHelper}.
 *
 * @author Philip Helger
 */
public final class PhiveBinaryHelperTest
{
  @Test
  public void testIsValidFileExtension ()
  {
    assertTrue (PhiveBinaryHelper.isValidFileExtension ("pdf"));
    assertFalse (PhiveBinaryHelper.isValidFileExtension ("PDF"));
    assertFalse (PhiveBinaryHelper.isValidFileExtension (".pdf"));
    assertFalse (PhiveBinaryHelper.isValidFileExtension (""));
    assertFalse (PhiveBinaryHelper.isValidFileExtension (null));
  }

  @Test
  public void testIsValidMimeType ()
  {
    assertTrue (PhiveBinaryHelper.isValidMimeType ("application/pdf"));
    assertFalse (PhiveBinaryHelper.isValidMimeType ("Application/PDF"));
    assertFalse (PhiveBinaryHelper.isValidMimeType ("text/xml; charset=utf-8"));
    assertFalse (PhiveBinaryHelper.isValidMimeType ("no-mime-type"));
    assertFalse (PhiveBinaryHelper.isValidMimeType (""));
    assertFalse (PhiveBinaryHelper.isValidMimeType (null));
  }

  @Test
  public void testGetUnifiedFileExtension ()
  {
    assertEquals ("pdf", PhiveBinaryHelper.getUnifiedFileExtension ("pdf"));
    assertEquals ("pdf", PhiveBinaryHelper.getUnifiedFileExtension ("PDF"));
    assertEquals ("pdf", PhiveBinaryHelper.getUnifiedFileExtension (".pdf"));
    assertEquals ("pdf", PhiveBinaryHelper.getUnifiedFileExtension (" .Pdf "));
    // Only one leading dot is removed
    assertNull (PhiveBinaryHelper.getUnifiedFileExtension ("..pdf"));
    assertNull (PhiveBinaryHelper.getUnifiedFileExtension ("."));
    assertNull (PhiveBinaryHelper.getUnifiedFileExtension (" "));
    assertNull (PhiveBinaryHelper.getUnifiedFileExtension (""));
    assertNull (PhiveBinaryHelper.getUnifiedFileExtension (null));
  }

  @Test
  public void testGetUnifiedMimeType ()
  {
    assertEquals ("application/pdf", PhiveBinaryHelper.getUnifiedMimeType ("application/pdf"));
    assertEquals ("application/pdf", PhiveBinaryHelper.getUnifiedMimeType ("Application/PDF"));
    assertEquals ("text/xml", PhiveBinaryHelper.getUnifiedMimeType ("text/xml; charset=UTF-8"));
    assertEquals ("text/xml", PhiveBinaryHelper.getUnifiedMimeType ("  text/xml;charset=UTF-8  "));
    assertNull (PhiveBinaryHelper.getUnifiedMimeType ("no-mime-type"));
    assertNull (PhiveBinaryHelper.getUnifiedMimeType (" "));
    assertNull (PhiveBinaryHelper.getUnifiedMimeType (""));
    assertNull (PhiveBinaryHelper.getUnifiedMimeType (null));
  }
}
