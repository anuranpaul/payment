import http from 'k6/http';
import encoding from 'k6/encoding';
import { check } from 'k6';

export const options = {
  stages: [
    { duration: '30s', target: 10 },
    { duration: '2m', target: 50 },
    { duration: '30s', target: 0 },
  ],
  thresholds: {
    http_req_duration: ['p(95)<500'],
    http_req_failed: ['rate<0.01'],
  },
};

export default function () {
  const body = JSON.stringify({
    transactionId: `k6-${__VU}-${__ITER}-${Date.now()}`,
    cardNumber: '4111111111111111',
    cardHolderName: 'Load Test',
    expiryMonth: 12,
    expiryYear: 2030,
    cvv: '123',
    amount: 10.00,
    currency: 'USD',
    merchantId: 'load-test',
  });
  const response = http.post(`${__ENV.BASE_URL || 'http://localhost:3000'}/api/payments/process`, body, {
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Basic ${encoding.b64encode(`${__ENV.PAYMENT_USERNAME}:${__ENV.PAYMENT_PASSWORD}`)}`,
    },
  });
  check(response, { 'accepted': (r) => r.status === 202 });
}
