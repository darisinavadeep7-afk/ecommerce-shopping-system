/**
 * Formats an order receipt matching ShopSphere's ReceiptExporter.java layout.
 */
export function formatOrderReceipt(order) {
  const lines = [
    '=====================================================',
    '          SHOPSPHERE E-COMMERCE MANAGEMENT           ',
    '                    ORDER RECEIPT                    ',
    '=====================================================',
    `Order ID        : #${order.id}`,
    `Order Date      : ${order.createdAt || 'N/A'}`,
    `Customer        : ${order.customerName || 'Customer'} (${order.customerEmail || ''})`,
    `Status          : ${order.status}`,
    `Payment Method  : ${order.paymentMethod}`,
    `Shipping Address: ${order.shippingAddress}`,
    '-----------------------------------------------------',
    `${'Product'.padEnd(28)} ${'Qty'.padStart(5)} ${'Price'.padStart(10)} ${'Subtotal'.padStart(10)}`,
    '-----------------------------------------------------',
  ];

  for (const item of order.items || []) {
    let name = item.productName || `Product #${item.productId}`;
    if (name.length > 27) {
      name = `${name.slice(0, 24)}...`;
    }
    lines.push(
      `${name.padEnd(28)} ${String(item.quantity).padStart(5)} ${Number(item.unitPrice).toFixed(2).padStart(10)} ${Number(item.subtotal).toFixed(2).padStart(10)}`
    );
  }

  lines.push('-----------------------------------------------------');
  lines.push(`GRAND TOTAL     : Rs. ${Number(order.totalAmount).toFixed(2)}`);
  lines.push('=====================================================');
  lines.push('Thank you for shopping with ShopSphere!');
  lines.push('');

  return lines.join('\n');
}
