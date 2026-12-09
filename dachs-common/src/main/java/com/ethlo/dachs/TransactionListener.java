package com.ethlo.dachs;

/**
 * Basic interface for listening for transaction events. Implement only the callbacks you need.
 * <p>
 * The callbacks run after the outcome of the transaction is final. An exception thrown from one of them is logged
 * and does not reach the caller.
 */
public interface TransactionListener
{
	/**
	 * Called after the transaction was rolled back
	 * @param txn The transaction status object of the transaction manager
	 */
	default void afterRollback(final Object txn)
	{
	}

	/**
	 * Called after the transaction was committed
	 * @param txn The transaction status object of the transaction manager
	 */
	default void afterCommit(final Object txn)
	{
	}

	/**
	 * Called after the transaction completed, whatever the outcome
	 * @param txn The transaction status object of the transaction manager
	 */
	default void afterComplete(final Object txn)
	{
	}
}
