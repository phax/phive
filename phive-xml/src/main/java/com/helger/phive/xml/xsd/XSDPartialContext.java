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
import javax.xml.xpath.XPath;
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
 * multiple threads at the same time. Only the deprecated variant with a pre-compiled
 * {@link XPathExpression} synchronises the evaluation on that object instead.
 *
 * @author Philip Helger
 */
@Immutable
public class XSDPartialContext
{
  private final String m_sXPath;
  private final NamespaceContext m_aNamespaceContext;
  private final XPathExpression m_aXE;
  private final Integer m_aMinNodeCount;
  private final Integer m_aMaxNodeCount;

  /**
   * Constructor with a pre-compiled XPath expression.
   *
   * @param aXE
   *        {@link XPathExpression} that must be satisfied. May not be <code>null</code>.
   * @param aMinNodeCount
   *        Minimum node count that must be present. May be <code>null</code> to indicate no minimum
   *        node count is necessary.
   * @param aMaxNodeCount
   *        Maximum node count that must be present. May be <code>null</code> to indicate no maximum
   *        node count is necessary.
   * @deprecated Use {@link #XSDPartialContext(String, NamespaceContext, Integer, Integer)} instead,
   *             because an {@link XPathExpression} is not thread-safe and all evaluations of it
   *             need to be synchronised
   */
  @Deprecated (forRemoval = true, since = "12.5.0")
  public XSDPartialContext (@NonNull final XPathExpression aXE,
                            @Nullable final Integer aMinNodeCount,
                            @Nullable final Integer aMaxNodeCount)
  {
    ValueEnforcer.notNull (aXE, "XPathExpression");
    m_sXPath = null;
    m_aNamespaceContext = null;
    m_aXE = aXE;
    m_aMinNodeCount = aMinNodeCount;
    m_aMaxNodeCount = aMaxNodeCount;
  }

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
    m_aXE = null;
    m_aMinNodeCount = aMinNodeCount;
    m_aMaxNodeCount = aMaxNodeCount;
  }

  /**
   * @return The XPath expression that selects the parts. May only be <code>null</code> if this
   *         context was created with a pre-compiled {@link XPathExpression}.
   * @since 12.5.0
   */
  @Nullable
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
   * @return The XPath expression to select the parts. Never <code>null</code>. If this context was
   *         created from an XPath String, a new {@link XPathExpression} is compiled on each call.
   * @deprecated An {@link XPathExpression} is not thread-safe. Use {@link #evaluateNodeSet(Node)}
   *             to evaluate it or {@link #getXPath()} to access the expression.
   */
  @NonNull
  @Deprecated (forRemoval = true, since = "12.5.0")
  public XPathExpression getXPathExpression ()
  {
    if (m_aXE != null)
      return m_aXE;
    return XPathHelper.createNewXPathExpression (m_aNamespaceContext, m_sXPath);
  }

  /**
   * Evaluate the XPath expression on the provided node. If this context was created from an XPath
   * String, a new {@link XPathExpression} is compiled for this evaluation. Otherwise the evaluation
   * of the pre-compiled {@link XPathExpression} is synchronised on that object, as it is not
   * thread-safe.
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
    if (m_aXE == null)
    {
      // A new expression per evaluation - thread-safe
      final XPathExpression aXE = XPathHelper.createNewXPathExpression (m_aNamespaceContext, m_sXPath);
      return (NodeList) aXE.evaluate (aNode, XPathConstants.NODESET);
    }

    // Shared pre-compiled expression
    synchronized (m_aXE)
    {
      return (NodeList) m_aXE.evaluate (aNode, XPathConstants.NODESET);
    }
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
    return new ToStringGenerator (this).appendIfNotNull ("XPath", m_sXPath)
                                       .appendIfNotNull ("NamespaceContext", m_aNamespaceContext)
                                       .appendIfNotNull ("XPathExpression", m_aXE)
                                       .append ("MinNodeCount", m_aMinNodeCount)
                                       .append ("MaxNodeCount", m_aMaxNodeCount)
                                       .getToString ();
  }

  /**
   * Create a new XSD partial context without a min and max node constraint.
   *
   * @param aXE
   *        {@link XPathExpression} that must be satisfied. May not be <code>null</code>.
   * @return The new XSDPartialContext and never <code>null</code>.
   * @since 6.0.4
   */
  @NonNull
  @Deprecated (forRemoval = true, since = "12.3.0")
  public static XSDPartialContext create (@NonNull final XPathExpression aXE)
  {
    return builder ().xpathExpression (aXE).build ();
  }

  /**
   * Create a new XSD partial context with a min and max node constraint of 1.
   *
   * @param aXE
   *        {@link XPathExpression} that must be satisfied. May not be <code>null</code>.
   * @return The new XSDPartialContext and never <code>null</code>.
   * @since 10.0.0
   */
  @NonNull
  @Deprecated (forRemoval = true, since = "12.3.0")
  public static XSDPartialContext createMandatory (@NonNull final XPathExpression aXE)
  {
    return builder ().xpathExpression (aXE).exactNodeCount (1).build ();
  }

  /**
   * Create a new XSD partial context with a min and max node constraint.
   *
   * @param aXE
   *        {@link XPathExpression} that must be satisfied. May not be <code>null</code>.
   * @param nMinNodeCount
   *        Minimum node count that must be present. Should be &gt; 0.
   * @param nMaxNodeCount
   *        Maximum node count that must be present. Should be &gt; 0.
   * @return The new XSDPartialContext and never <code>null</code>.
   * @since 6.0.4
   */
  @NonNull
  @Deprecated (forRemoval = true, since = "12.3.0")
  public static XSDPartialContext create (@NonNull final XPathExpression aXE,
                                          @Nonnegative final int nMinNodeCount,
                                          @Nonnegative final int nMaxNodeCount)
  {
    return builder ().xpathExpression (aXE).minNodeCount (nMinNodeCount).maxNodeCount (nMaxNodeCount).build ();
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
    private XPathExpression m_aXE;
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
      m_aXE = aSrc.m_aXE;
      m_aMinNodeCount = aSrc.m_aMinNodeCount;
      m_aMaxNodeCount = aSrc.m_aMaxNodeCount;
    }

    /**
     * Set the XPath expression that selects the nodes to validate. A new {@link XPathExpression} is
     * compiled for every evaluation. This replaces a previously set pre-compiled XPath expression.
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
      m_aXE = null;
      return this;
    }

    /**
     * Set the pre-compiled XPath expression that selects the nodes to validate. This replaces a
     * previously set XPath String.
     *
     * @param a
     *        The XPath expression to use. May be <code>null</code>.
     * @return this for chaining
     * @deprecated Use {@link #xpath(String, NamespaceContext)} instead, because an
     *             {@link XPathExpression} is not thread-safe and all evaluations of it need to be
     *             synchronised
     */
    @NonNull
    @Deprecated (forRemoval = true, since = "12.5.0")
    public final XSDPartialContextBuilder xpathExpression (@Nullable final XPathExpression a)
    {
      m_sXPath = null;
      m_aNamespaceContext = null;
      m_aXE = a;
      return this;
    }

    /**
     * Compile the provided XPath string with the provided {@link XPath} object (that also defines
     * the namespace context) and use it as the XPath expression that selects the nodes to validate.
     *
     * @param aXPath
     *        The XPath object used to compile the expression. May not be <code>null</code>.
     * @param sXPath
     *        The XPath expression to compile. May neither be <code>null</code> nor empty.
     * @return this for chaining
     * @throws IllegalArgumentException
     *         if the XPath expression cannot be compiled
     * @deprecated Use {@link #xpath(String, NamespaceContext)} instead, because an
     *             {@link XPathExpression} is not thread-safe and all evaluations of it need to be
     *             synchronised
     */
    @NonNull
    @Deprecated (forRemoval = true, since = "12.5.0")
    public final XSDPartialContextBuilder xpathExpression (@NonNull final XPath aXPath,
                                                           @NonNull @Nonempty final String sXPath)
    {
      return xpathExpression (XPathHelper.createNewXPathExpression (aXPath, sXPath));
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
      if (StringHelper.isEmpty (m_sXPath) && m_aXE == null)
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

      if (m_aXE != null)
        return new XSDPartialContext (m_aXE, m_aMinNodeCount, m_aMaxNodeCount);
      return new XSDPartialContext (m_sXPath, m_aNamespaceContext, m_aMinNodeCount, m_aMaxNodeCount);
    }
  }
}
