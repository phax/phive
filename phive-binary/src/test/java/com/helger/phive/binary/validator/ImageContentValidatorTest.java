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

import static com.helger.phive.binary.mock.MockBinaryContent.createImage;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.helger.io.resource.inmemory.ReadableResourceByteArray;

/**
 * Test class for class {@link ImageContentValidator}.
 *
 * @author Philip Helger
 */
public final class ImageContentValidatorTest
{
  @Test
  public void testMaxPixels ()
  {
    // The test images have 20 x 10 pixels
    final byte [] aPNG = createImage ("png");
    assertTrue (new ImageContentValidator ("png", 200).isValidContent (aPNG));
    assertFalse (new ImageContentValidator ("png", 199).isValidContent (aPNG));
    assertEquals (ImageContentValidator.DEFAULT_MAX_PIXELS, new ImageContentValidator ("png").getMaxPixels ());
  }

  @Test
  public void testUnknownFormat ()
  {
    // The JDK has no reader - never valid, but can be created
    final ImageContentValidator aCV = new ImageContentValidator ("psd");
    assertFalse (aCV.isValidContent (createImage ("png")));
  }

  @Test
  public void testStream ()
  {
    final ImageContentValidator aCV = new ImageContentValidator ("png");
    assertTrue (aCV.isValidContent (new ReadableResourceByteArray (createImage ("png"))));
    assertFalse (aCV.isValidContent (new ReadableResourceByteArray (createImage ("jpeg"))));
    assertFalse (aCV.isValidContent (new ReadableResourceByteArray (new byte [0])));
  }
}
