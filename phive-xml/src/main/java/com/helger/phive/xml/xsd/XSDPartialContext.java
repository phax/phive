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

import javax.xml.namespace.NamespaceContext;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpression;
import javax.xml.xpath.XPathExpressionException;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import com.helger.annotation.Nonempty;
import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.builder.IBuilder;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.xml.xpath.XPathHelper;

/**
 * This class defines the constraints validated in the {@link ValidationExecutorXSDPartial} and the
 * {@link com.helger.phive.xml.partial.ValidationExecutorPartial}
 * <p>
 * An {@link XPathExpression} is not thread-safe according to its specification. Therefore the
 * XPath is stored as a String together with its namespace context and a new
 * {@link XPathExpression} is compiled for every evaluation, so that a context can be used from
 * multiple threads at the same time.
 *
 * @author Philip Helger
 */
@Immutable
public class XSDPartialContext
{
  private final String m_sXPath;
  private final NamespaceContext m_aNamespaceContext;
  private final Integer m_aMinNodeCount;
  private final Integer m_aMaxNodeCount;

  /**
   * Constructor
   *
   * @param sXPath
   *        The XPath expression that selects the parts. May neither be <code>null</code> nor
   *        empty.
   * @param aNamespaceContext
   *        The namespace context used to resolve the prefixes of the XPath expression. May be
   *        <code>null</code>.
   * @param aMinNodeCount
   *        Minimum node count that must be present. May be <code>null</code> to indicate no minimum
   *        node count is necessary.
   * @param aMaxNodeCount
   *        Maximum node count that must be present. May be <code>null</code> to indicate no maximum
   *        node count is necessary.
   * @throws IllegalArgumentException
   *         if the XPath expression cannot be compiled
   * @since 12.5.0
   */
  public XSDPartialContext (@NonNull @Nonempty final String sXPath,
                            @Nullable final NamespaceContext aNamespaceContext,
                            @Nullable final Integer aMinNodeCount,
                            @Nullable final Integer aMaxNodeCount)
  {
    ValueEnforcer.notEmpty (sXPath, "XPath");
    // Compile once, to detect errors early
    XPathHelper.createNewXPathExpression (aNamespaceContext, sXPath);
    m_sXPath = sXPath;
    m_aNamespaceContext = aNamespaceContext;
    m_aMinNodeCount = aMinNodeCount;
    m_aMaxNodeCount = aMaxNodeCount;
  }

  /**
   * @return The XPath expression that selects the parts. Neither <code>null</code> nor empty.
   * @since 12.5.0
   */
  @NonNull
  @Nonempty
  public String getXPath ()
  {
    return m_sXPath;
  }

  /**
   * @return The namespace context used to resolve the prefixes of {@link #getXPath()}. May be
   *         <code>null</code>.
   * @since 12.5.0
   */
  @Nullable
  public NamespaceContext getNamespaceContext ()
  {
    return m_aNamespaceContext;
  }

  /**
   * Evaluate the XPath expression on the provided node. A new {@link XPathExpression} is compiled
   * for each evaluation, as it is not thread-safe.
   *
   * @param aNode
   *        The node to evaluate the expression on. May not be <code>null</code>.
   * @return The matching nodes. Never <code>null</code>.
   * @throws XPathExpressionException
   *         If the expression cannot be evaluated
   * @since 12.5.0
   */
  @NonNull
  public NodeList evaluateNodeSet (@NonNull final Node aNode) throws XPathExpressionException
  {
    // A new expression per evaluation - thread-safe
    final XPathExpression aXE = XPathHelper.createNewXPathExpression (m_aNamespaceContext, m_sXPath);
    return (NodeList) aXE.evaluate (aNode, XPathConstants.NODESET);
  }

  public boolean hasMinNodeCount ()
  {
    return m_aMinNodeCount != null;
  }

  public int getMinNodeCount ()
  {
    return m_aMinNodeCount.intValue ();
  }

  public boolean hasMaxNodeCount ()
  {
    return m_aMaxNodeCount != null;
  }

  public int getMaxNodeCount ()
  {
    return m_aMaxNodeCount.intValue ();
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (this).append ("XPath", m_sXPath)
                                       .appendIfNotNull ("NamespaceContext", m_aNamespaceContext)
                                       .append ("MinNodeCount", m_aMinNodeCount)
                                       .append ("MaxNodeCount", m_aMaxNodeCount)
                                       .getToString ();
  }

  /**
   * @return A new builder for {@link XSDPartialContext} objects. Never <code>null</code>.
   * @since 12.3.0
   */
  @NonNull
  public static XSDPartialContextBuilder builder ()
  {
    return new XSDPartialContextBuilder ();
  }

  /**
   * Create a new builder that is pre-filled with the values of the provided context.
   *
   * @param aSrc
   *        The source context to copy from. May not be <code>null</code>.
   * @return A new builder for {@link XSDPartialContext} objects. Never <code>null</code>.
   * @since 12.3.0
   */
  @NonNull
  public static XSDPartialContextBuilder builder (@NonNull final XSDPartialContext aSrc)
  {
    return new XSDPartialContextBuilder (aSrc);
  }

  /**
   * Builder class for {@link XSDPartialContext} objects.
   *
   * @author Philip Helger
   * @since 12.3.0
   */
  @NotThreadSafe
  public static class XSDPartialContextBuilder implements IBuilder <XSDPartialContext>
  {
    private String m_sXPath;
    private NamespaceContext m_aNamespaceContext;
    private Integer m_aMinNodeCount;
    private Integer m_aMaxNodeCount;

    public XSDPartialContextBuilder ()
    {}

    /**
     * Copy constructor from an existing {@link XSDPartialContext}.
     *
     * @param aSrc
     *        The source context to copy from. May not be <code>null</code>.
     */
    public XSDPartialContextBuilder (@NonNull final XSDPartialContext aSrc)
    {
      ValueEnforcer.notNull (aSrc, "Src");
      m_sXPath = aSrc.m_sXPath;
      m_aNamespaceContext = aSrc.m_aNamespaceContext;
      m_aMinNodeCount = aSrc.m_aMinNodeCount;
      m_aMaxNodeCount = aSrc.m_aMaxNodeCount;
    }

    /**
     * Set the XPath expression that selects the nodes to validate. A new {@link XPathExpression} is
     * compiled for every evaluation.
     *
     * @param sXPath
     *        The XPath expression to use. May be <code>null</code>.
     * @param aNamespaceContext
     *        The namespace context used to resolve the prefixes of the XPath expression. May be
     *        <code>null</code>.
     * @return this for chaining
     * @since 12.5.0
     */
    @NonNull
    public final XSDPartialContextBuilder xpath (@Nullable final String sXPath,
                                                 @Nullable final NamespaceContext aNamespaceContext)
    {
      m_sXPath = sXPath;
      m_aNamespaceContext = aNamespaceContext;
      return this;
    }

    /**
     * Set the minimum number of nodes that must be selected.
     *
     * @param a
     *        The minimum node count. May be <code>null</code> to indicate that no minimum node
     *        count is required.
     * @return this for chaining
     */
    @NonNull
    public final XSDPartialContextBuilder minNodeCount (@Nullable final Integer a)
    {
      m_aMinNodeCount = a;
      return this;
    }

    /**
     * Set the minimum number of nodes that must be selected.
     *
     * @param n
     *        The minimum node count. Must be &ge; 0.
     * @return this for chaining
     */
    @NonNull
    public final XSDPartialContextBuilder minNodeCount (@Nonnegative final int n)
    {
      return minNodeCount (Integer.valueOf (n));
    }

    /**
     * Set the maximum number of nodes that may be selected.
     *
     * @param a
     *        The maximum node count. May be <code>null</code> to indicate that no maximum node
     *        count is required.
     * @return this for chaining
     */
    @NonNull
    public final XSDPartialContextBuilder maxNodeCount (@Nullable final Integer a)
    {
      m_aMaxNodeCount = a;
      return this;
    }

    /**
     * Set the maximum number of nodes that may be selected.
     *
     * @param n
     *        The maximum node count. Must be &ge; 0.
     * @return this for chaining
     */
    @NonNull
    public final XSDPartialContextBuilder maxNodeCount (@Nonnegative final int n)
    {
      return maxNodeCount (Integer.valueOf (n));
    }

    /**
     * Set the minimum and maximum number of nodes to the same value.
     *
     * @param n
     *        The exact node count. Must be &ge; 0.
     * @return this for chaining
     */
    @NonNull
    public final XSDPartialContextBuilder exactNodeCount (@Nonnegative final int n)
    {
      return minNodeCount (n).maxNodeCount (n);
    }

    /**
     * Remove the minimum and maximum node count constraints.
     *
     * @return this for chaining
     */
    @NonNull
    public final XSDPartialContextBuilder noNodeCountConstraint ()
    {
      return minNodeCount ((Integer) null).maxNodeCount ((Integer) null);
    }

    @NonNull
    public XSDPartialContext build ()
    {
      if (StringHelper.isEmpty (m_sXPath))
        throw new IllegalStateException ("XPath expression is missing");
      if (m_aMinNodeCount != null && m_aMinNodeCount.intValue () < 0)
        throw new IllegalStateException ("The minimum node count may not be negative");
      if (m_aMaxNodeCount != null && m_aMaxNodeCount.intValue () < 0)
        throw new IllegalStateException ("The maximum node count may not be negative");
      if (m_aMinNodeCount != null &&
          m_aMaxNodeCount != null &&
          m_aMinNodeCount.intValue () > m_aMaxNodeCount.intValue ())
        throw new IllegalStateException ("The minimum node count (" +
                                         m_aMinNodeCount +
                                         ") may not be greater than the maximum node count (" +
                                         m_aMaxNodeCount +
                                         ")");

      return new XSDPartialContext (m_sXPath, m_aNamespaceContext, m_aMinNodeCount, m_aMaxNodeCount);
    }
  }
}
