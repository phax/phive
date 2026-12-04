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

import static com.helger.phive.binary.mock.MockBinaryContent.CFB_DIRECTORY_OFFSET;
import static com.helger.phive.binary.mock.MockBinaryContent.CFB_FAT_OFFSET;
import static com.helger.phive.binary.mock.MockBinaryContent.createCompoundFile;
import static com.helger.phive.binary.mock.MockBinaryContent.setUInt16;
import static com.helger.phive.binary.mock.MockBinaryContent.setUInt32;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.helger.io.resource.inmemory.ReadableResourceByteArray;

/**
 * Test class for class {@link OLE2ContentValidator}.
 *
 * @author Philip Helger
 */
public final class OLE2ContentValidatorTest
{
  private static final OLE2ContentValidator XLS = new OLE2ContentValidator ("Workbook", "Book");

  @Test
  public void testValid ()
  {
    assertTrue (XLS.isValidContent (createCompoundFile ("Workbook", 100)));
    // Stream names are compared case insensitively, as in [MS-CFB]
    assertTrue (XLS.isValidContent (createCompoundFile ("WORKBOOK", 100)));
    assertTrue (XLS.isValidContent (new ReadableResourceByteArray (createCompoundFile ("Book", 100))));
  }

  @Test
  public void testWrongStream ()
  {
    assertFalse (XLS.isValidContent (createCompoundFile ("WordDocument", 100)));
    // Empty stream
    assertFalse (XLS.isValidContent (createCompoundFile ("Workbook", 0)));
  }

  @Test
  public void testBrokenHeader ()
  {
    byte [] aData = createCompoundFile ("Workbook", 100);
    // Big endian byte order mark
    setUInt16 (aData, 28, 0xfeff);
    assertFalse (XLS.isValidContent (aData));

    aData = createCompoundFile ("Workbook", 100);
    // Version 3 with 4096 byte sectors
    setUInt16 (aData, 30, 12);
    assertFalse (XLS.isValidContent (aData));

    aData = createCompoundFile ("Workbook", 100);
    // More FAT sectors than sectors in the file
    setUInt32 (aData, 44, 100);
    assertFalse (XLS.isValidContent (aData));

    // Too short
    final byte [] aShort = new byte [1024];
    System.arraycopy (createCompoundFile ("Workbook", 100), 0, aShort, 0, aShort.length);
    assertFalse (XLS.isValidContent (aShort));
    assertFalse (XLS.isValidContent (new byte [0]));
  }

  @Test
  public void testBrokenChains ()
  {
    byte [] aData = createCompoundFile ("Workbook", 100);
    // The directory sector chain points to itself
    setUInt32 (aData, CFB_FAT_OFFSET + 4, 1);
    assertFalse (XLS.isValidContent (aData));

    aData = createCompoundFile ("Workbook", 100);
    // The directory starts outside of the file
    setUInt32 (aData, 48, 77);
    assertFalse (XLS.isValidContent (aData));
  }

  @Test
  public void testBrokenDirectory ()
  {
    byte [] aData = createCompoundFile ("Workbook", 100);
    // The stream is its own left sibling - a cycle in the tree
    setUInt32 (aData, CFB_DIRECTORY_OFFSET + 128 + 68, 1);
    assertFalse (XLS.isValidContent (aData));

    aData = createCompoundFile ("Workbook", 100);
    // A sibling ID beyond the directory
    setUInt32 (aData, CFB_DIRECTORY_OFFSET + 128 + 72, 1000);
    assertFalse (XLS.isValidContent (aData));

    aData = createCompoundFile ("Workbook", 100);
    // Odd name length
    setUInt16 (aData, CFB_DIRECTORY_OFFSET + 128 + 64, 17);
    assertFalse (XLS.isValidContent (aData));

    aData = createCompoundFile ("Workbook", 100);
    // Entry 0 is not the root storage
    aData[CFB_DIRECTORY_OFFSET + 66] = 1;
    assertFalse (XLS.isValidContent (aData));
  }
}
