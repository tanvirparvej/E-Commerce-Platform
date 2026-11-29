import http from 'k6/http';
import { check, sleep } from 'k6';
import { uuidv4 } from 'https://jslib.k6.io/k6-utils/1.4.0/index.js';

export const options = {
  stages: [
    { duration: '15s', target: 10 },
    { duration: '30s', target: 25 },
    { duration: '15s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.02'],
    http_req_duration: ['p(95)<500'],
  },
};

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';

export default function () {
  // 1. Browse storefront catalog via BFF / Gateway
  const catalogRes = http.get(`${BASE_URL}/api/v1/catalog/products?page=0&size=12`);
  check(catalogRes, {
    'catalog status 200': (r) => r.status === 200,
  });

  // 2. Guest cart add (if SKU is provided via env)
  if (__ENV.TEST_SKU) {
    const guestId = uuidv4();
    const cartRes = http.post(
      `${BASE_URL}/api/v1/cart/items`,
      JSON.stringify({ sku: __ENV.TEST_SKU, quantity: 1 }),
      {
        headers: {
          'Content-Type': 'application/json',
          'X-Guest-Id': guestId,
        },
      }
    );
    check(cartRes, {
      'cart add 200/201': (r) => r.status === 200 || r.status === 201,
    });
  }

  sleep(1);
}
