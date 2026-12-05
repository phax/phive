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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.Test;

import com.helger.base.io.iface.IHasInputStream;
import com.helger.base.io.nonblocking.NonBlockingByteArrayInputStream;
import com.helger.base.io.stream.StreamHelper;
import com.helger.base.io.streamprovider.ByteArrayInputStreamProvider;
import com.helger.phive.api.source.ValidationSourceBinary;

/**
 * Test class for class {@link ValidationSourceDocument}.
 *
 * @author Philip Helger
 */
public final class ValidationSourceDocumentTest
{
  /** Test vector "abc" from FIPS 180-2 */
  private static final String SHA256_ABC = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

  @Test
  public void testBasic ()
  {
    final byte [] aBytes = "abc".getBytes (StandardCharsets.US_ASCII);
    final ValidationSourceDocument aDoc = ValidationSourceDocument.create (aBytes, "a.xml", "application/xml", null);
    assertEquals (3, aDoc.getSize ());
    assertEquals (SHA256_ABC, aDoc.getSha256Hex ());
    assertTrue (aDoc.hasFileName ());
    assertEquals ("a.xml", aDoc.getFileName ());
    assertEquals ("application/xml", aDoc.getMimeType ());
    assertFalse (aDoc.hasDescription ());
    assertTrue (aDoc.hasContent ());
    assertEquals ("abc", new String (StreamHelper.getAllBytes (aDoc.getContent ()), StandardCharsets.US_ASCII));
  }

  @Test
  public void testEmpty ()
  {
    final ValidationSourceDocument aDoc = ValidationSourceDocument.create (new byte [0],
                                                                           null,
                                                                           "application/octet-stream",
                                                                           "Nothing");
    assertEquals (0, aDoc.getSize ());
    assertEquals ("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", aDoc.getSha256Hex ());
    assertFalse (aDoc.hasFileName ());
    assertTrue (aDoc.hasDescription ());
  }

  @Test
  public void testFromStream ()
  {
    final IHasInputStream aISP = new ByteArrayInputStreamProvider ("abc".getBytes (StandardCharsets.US_ASCII));
    final ValidationSourceDocument aDoc = ValidationSourceDocument.create (aISP, "a.xml", "application/xml", null);
    assertNotNull (aDoc);
    assertEquals (3, aDoc.getSize ());
    assertEquals (SHA256_ABC, aDoc.getSha256Hex ());
    // Readable multiple times, so it is kept
    assertSame (aISP, aDoc.getContent ());
  }

  @Test
  public void testFromStreamReadOnce ()
  {
    final IHasInputStream aISP = new IHasInputStream ()
    {
      public InputStream getInputStream ()
      {
        return new NonBlockingByteArrayInputStream ("abc".getBytes (StandardCharsets.US_ASCII));
      }

      public boolean isReadMultiple ()
      {
        return false;
      }
    };
    final ValidationSourceDocument aDoc = ValidationSourceDocument.create (aISP, null, "application/xml", null);
    assertNotNull (aDoc);
    assertEquals (SHA256_ABC, aDoc.getSha256Hex ());
    // Cannot be read again, so it cannot be embedded
    assertFalse (aDoc.hasContent ());
  }

  @Test
  public void testFromValidationSource ()
  {
    final byte [] aBytes = "abc".getBytes (StandardCharsets.US_ASCII);

    // The path is removed from the system ID
    ValidationSourceDocument aDoc = ValidationSourceDocument.createFromValidationSource (ValidationSourceBinary.create ("/data/in/a.xml",
                                                                                                                        aBytes),
                                                                                         "application/xml",
                                                                                         "desc");
    assertNotNull (aDoc);
    assertEquals ("a.xml", aDoc.getFileName ());
    assertEquals ("desc", aDoc.getDescription ());
    assertEquals (SHA256_ABC, aDoc.getSha256Hex ());
    assertTrue (aDoc.hasContent ());

    aDoc = ValidationSourceDocument.createFromValidationSource (ValidationSourceBinary.create (null, aBytes),
                                                                "application/xml",
                                                                null);
    assertNotNull (aDoc);
    assertFalse (aDoc.hasFileName ());

    // A partial source does not provide the original content
    assertNull (ValidationSourceDocument.createFromValidationSource (ValidationSourceBinary.createPartial ("a.xml",
                                                                                                           aBytes),
                                                                     "application/xml",
                                                                     null));
  }
}
