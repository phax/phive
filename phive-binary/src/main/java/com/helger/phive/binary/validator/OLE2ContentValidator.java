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

import java.nio.charset.StandardCharsets;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.array.ArrayHelper;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsHashSet;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsSet;
import com.helger.phive.binary.EPhiveContentValidationMode;
import com.helger.phive.binary.IPhiveContentValidator;

/**
 * A content validator for {@link EPhiveContentValidationMode#FULL_PARSE} of OLE2 Compound File
 * Binary documents ([MS-CFB]), the container of the binary Microsoft Office formats like XLS. The
 * content is valid if the header, the FAT and the directory of the compound file are consistent and
 * the root storage directly contains a non-empty stream with one of the expected names (e.g.
 * <code>Workbook</code> for XLS). The content of that stream is not parsed.
 *
 * @author Philip Helger
 * @since 13.0.2
 */
@Immutable
public class OLE2ContentValidator implements IPhiveContentValidator
{
  /** The signature of every compound file */
  public static final byte [] SIGNATURE = { (byte) 0xd0,
                                            (byte) 0xcf,
                                            0x11,
                                            (byte) 0xe0,
                                            (byte) 0xa1,
                                            (byte) 0xb1,
                                            0x1a,
                                            (byte) 0xe1 };

  private static final int HEADER_SIZE = 512;
  private static final int DIRECTORY_ENTRY_SIZE = 128;
  /** The number of FAT sector locations in the header */
  private static final int HEADER_DIFAT_ENTRIES = 109;
  private static final long MAX_REGULAR_SECTOR = 0xfffffffaL;
  private static final long END_OF_CHAIN = 0xfffffffeL;
  private static final long NO_STREAM = 0xffffffffL;
  /** Marker for an inconsistent structure */
  private static final long INVALID = -1;
  private static final int OBJECT_TYPE_STREAM = 2;
  private static final int OBJECT_TYPE_ROOT_STORAGE = 5;

  private final ICommonsSet <String> m_aStreamNames;

  /**
   * Constructor
   *
   * @param aStreamNames
   *        The names of the streams, one of which must be directly below the root storage. Compared
   *        case insensitively. May neither be <code>null</code> nor empty.
   */
  public OLE2ContentValidator (@NonNull @Nonempty final String... aStreamNames)
  {
    ValueEnforcer.notEmptyNoNullValue (aStreamNames, "StreamNames");
    m_aStreamNames = new CommonsHashSet <> (aStreamNames);
  }

  private static int _getUInt16 (@NonNull final byte [] aData, final long nOffset)
  {
    final int nOfs = (int) nOffset;
    return (aData[nOfs] & 0xff) | (aData[nOfs + 1] & 0xff) << 8;
  }

  private static long _getUInt32 (@NonNull final byte [] aData, final long nOffset)
  {
    final int nOfs = (int) nOffset;
    return (aData[nOfs] & 0xffL) |
           (aData[nOfs + 1] & 0xffL) << 8 |
           (aData[nOfs + 2] & 0xffL) << 16 |
           (aData[nOfs + 3] & 0xffL) << 24;
  }

  /**
   * The structure of the compound file, as far as needed to walk the directory.
   */
  @NotThreadSafe
  private static final class CompoundFile
  {
    private final byte [] m_aData;
    private final int m_nSectorSize;
    private final long m_nSectorCount;
    private final ICommonsList <Long> m_aFATSectors;

    CompoundFile (@NonNull final byte [] aData,
                  final int nSectorSize,
                  final long nSectorCount,
                  @NonNull final ICommonsList <Long> aFATSectors)
    {
      m_aData = aData;
      m_nSectorSize = nSectorSize;
      m_nSectorCount = nSectorCount;
      m_aFATSectors = aFATSectors;
    }

    boolean isValidSector (final long nSector)
    {
      return nSector >= 0 && nSector <= MAX_REGULAR_SECTOR && nSector < m_nSectorCount;
    }

    long getSectorOffset (final long nSector)
    {
      // Sector 0 follows the header, which occupies one sector
      return (nSector + 1) * m_nSectorSize;
    }

    /**
     * @return The next sector of the chain, or {@link #INVALID}
     */
    long getNextSector (final long nSector)
    {
      final int nEntriesPerSector = m_nSectorSize / 4;
      final long nFATIndex = nSector / nEntriesPerSector;
      if (nFATIndex >= m_aFATSectors.size ())
        return INVALID;
      final long nFATSector = m_aFATSectors.get ((int) nFATIndex).longValue ();
      if (!isValidSector (nFATSector))
        return INVALID;
      return _getUInt32 (m_aData, getSectorOffset (nFATSector) + (nSector % nEntriesPerSector) * 4);
    }
  }

  /**
   * Read the header and the locations of all FAT sectors.
   *
   * @return <code>null</code> if the header is inconsistent
   */
  private static CompoundFile _readHeader (@NonNull final byte [] aData)
  {
    if (aData.length < HEADER_SIZE || !ArrayHelper.startsWith (aData, SIGNATURE))
      return null;
    // Byte order mark: little endian
    if (_getUInt16 (aData, 28) != 0xfffe)
      return null;
    final int nMajorVersion = _getUInt16 (aData, 26);
    final int nSectorShift = _getUInt16 (aData, 30);
    if (!(nMajorVersion == 3 && nSectorShift == 9) && !(nMajorVersion == 4 && nSectorShift == 12))
      return null;
    final int nSectorSize = 1 << nSectorShift;
    final long nSectorCount = (aData.length - (long) nSectorSize) / nSectorSize;
    if (nSectorCount <= 0)
      return null;

    final long nFATSectorCount = _getUInt32 (aData, 44);
    if (nFATSectorCount == 0 || nFATSectorCount > nSectorCount)
      return null;

    // The first FAT sector locations are in the header, the others in the DIFAT sector chain
    final ICommonsList <Long> aFATSectors = new CommonsArrayList <> ();
    for (int i = 0; i < HEADER_DIFAT_ENTRIES && aFATSectors.size () < nFATSectorCount; ++i)
      aFATSectors.add (Long.valueOf (_getUInt32 (aData, 76 + i * 4L)));
    final int nEntriesPerDIFATSector = nSectorSize / 4 - 1;
    long nDIFATSector = _getUInt32 (aData, 68);
    long nDIFATSectorsRead = 0;
    final long nDIFATSectorCount = _getUInt32 (aData, 72);
    while (aFATSectors.size () < nFATSectorCount)
    {
      if (nDIFATSector > MAX_REGULAR_SECTOR || nDIFATSector >= nSectorCount || ++nDIFATSectorsRead > nDIFATSectorCount)
        return null;
      final long nOffset = (nDIFATSector + 1) * nSectorSize;
      for (int i = 0; i < nEntriesPerDIFATSector && aFATSectors.size () < nFATSectorCount; ++i)
        aFATSectors.add (Long.valueOf (_getUInt32 (aData, nOffset + i * 4L)));
      // The last entry is the location of the next DIFAT sector
      nDIFATSector = _getUInt32 (aData, nOffset + nEntriesPerDIFATSector * 4L);
    }
    return new CompoundFile (aData, nSectorSize, nSectorCount, aFATSectors);
  }

  /**
   * @return The offsets of all directory sectors, or <code>null</code> if the chain is inconsistent
   */
  private static ICommonsList <Long> _readDirectorySectorOffsets (@NonNull final CompoundFile aCF)
  {
    final ICommonsList <Long> ret = new CommonsArrayList <> ();
    long nSector = _getUInt32 (aCF.m_aData, 48);
    while (nSector != END_OF_CHAIN)
    {
      // A chain can never be longer than the number of sectors - otherwise it is a loop
      if (!aCF.isValidSector (nSector) || ret.size () >= aCF.m_nSectorCount)
        return null;
      ret.add (Long.valueOf (aCF.getSectorOffset (nSector)));
      nSector = aCF.getNextSector (nSector);
      if (nSector == INVALID)
        return null;
    }
    return ret.isEmpty () ? null : ret;
  }

  private boolean _isExpectedStream (@NonNull final String sName)
  {
    for (final String sStreamName : m_aStreamNames)
      if (sStreamName.equalsIgnoreCase (sName))
        return true;
    return false;
  }

  /**
   * @return The names of the streams, one of which must be directly below the root storage.
   */
  @NonNull
  @Nonempty
  @ReturnsMutableCopy
  public final ICommonsSet <String> getAllStreamNames ()
  {
    return m_aStreamNames.getClone ();
  }

  public boolean isValidContent (@NonNull final byte [] aData)
  {
    ValueEnforcer.notNull (aData, "Data");
    final CompoundFile aCF = _readHeader (aData);
    if (aCF == null)
      return false;
    final ICommonsList <Long> aDirSectorOffsets = _readDirectorySectorOffsets (aCF);
    if (aDirSectorOffsets == null)
      return false;

    final int nEntriesPerSector = aCF.m_nSectorSize / DIRECTORY_ENTRY_SIZE;
    final long nEntryCount = (long) aDirSectorOffsets.size () * nEntriesPerSector;

    // Entry 0 is the root storage
    final long nRootOffset = aDirSectorOffsets.getFirstOrNull ().longValue ();
    if ((aData[(int) nRootOffset + 66] & 0xff) != OBJECT_TYPE_ROOT_STORAGE)
      return false;

    // The children of a storage form a tree via the left and right sibling IDs - walk it
    // iteratively, every entry at most once
    final ICommonsList <Long> aOpen = new CommonsArrayList <> (Long.valueOf (_getUInt32 (aData, nRootOffset + 76)));
    final ICommonsSet <Long> aVisited = new CommonsHashSet <> ();
    boolean bFound = false;
    while (aOpen.isNotEmpty ())
    {
      final long nID = aOpen.removeLastOrNull ().longValue ();
      if (nID == NO_STREAM)
        continue;
      if (nID >= nEntryCount || !aVisited.add (Long.valueOf (nID)))
        return false;

      final long nOffset = aDirSectorOffsets.get ((int) (nID / nEntriesPerSector)).longValue () +
                           (nID % nEntriesPerSector) * DIRECTORY_ENTRY_SIZE;
      // Length in bytes including the terminating null character
      final int nNameLength = _getUInt16 (aData, nOffset + 64);
      if (nNameLength < 2 || nNameLength > 64 || (nNameLength % 2) != 0)
        return false;
      final String sName = new String (aData, (int) nOffset, nNameLength - 2, StandardCharsets.UTF_16LE);
      final int nObjectType = aData[(int) nOffset + 66] & 0xff;
      // Only the low 32 bits of the size - in version 3 files the high 32 bits may contain garbage
      final long nStreamSize = _getUInt32 (aData, nOffset + 120);
      if (nObjectType == OBJECT_TYPE_STREAM && nStreamSize != 0 && _isExpectedStream (sName))
        bFound = true;

      aOpen.add (Long.valueOf (_getUInt32 (aData, nOffset + 68)));
      aOpen.add (Long.valueOf (_getUInt32 (aData, nOffset + 72)));
    }
    return bFound;
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (null).append ("StreamNames", m_aStreamNames).getToString ();
  }
}
