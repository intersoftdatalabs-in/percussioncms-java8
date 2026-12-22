import { test, expect, Page } from '@playwright/test';
import { loginAsLdapUser, BASE_URL, LDAP_PASSWORD, LDAP_USERNAME } from '../helpers/auth';
import { editorFrame, openContentTab, widgetOnPage } from '../helpers/widgets-ui';

/**
 * LDAP verification for issue #586 (LocalContent 7410 on empty widgets, LDAP/editors with many mapped roles).
 *
 * These tests need the OpenLDAP test setup on the help server (percussioncmshelp.intsof.com):
 *  - OpenLDAP container (osixia/openldap:1.5.0) with user `ldap586` whose only role attribute is
 *    ou=Issue586Editor (password in .env as LDAP_PASSWORD; deliberately different from the backend password)
 *  - a `DirectorySet - ldap586` directory/role provider in rxconfig/Server/config.xml
 *  - a backend user record for ldap586 with the Issue586Editor role (as a directory import would create)
 *  - custom workflow Issue586CustomWf (181) + folder /Sites/cmstesting.intsof.com/mayank/issue586-custom-wf
 *  - page issue586-qa-new.html with the populated Accordion widget (percAccordion586)
 *
 * Run it against the help server (skipping the QA-site setup project, which is for local installs):
 *   DEV_PERCUSSION_URL=https://percussioncmshelp.intsof.com:9991 LDAP_PASSWORD=... npm test -- tests/bugs/bug-586-ldap.spec.ts --no-deps
 *
 * Object ids can be overridden with LDAP_PAGE_ID / LDAP_ASSET_ID / LDAP_COPY_PAGE_ID / LDAP_EMPTY_WIDGET_* env vars.
 */

const PAGE_ID = process.env.LDAP_PAGE_ID || '16777215-101-60673';
const ASSET_ID = process.env.LDAP_ASSET_ID || '16777215-101-60674';
const WIDGET_ID = process.env.LDAP_WIDGET_ID || '439900741';
const WIDGET_DEF = process.env.LDAP_WIDGET_DEF || 'percAccordion586';
const COPY_PAGE_ID = process.env.LDAP_COPY_PAGE_ID || '16777215-101-60644';
const EMPTY_WIDGET_ID = process.env.LDAP_EMPTY_WIDGET_ID || '793211715';
const EMPTY_WIDGET_DEF = process.env.LDAP_EMPTY_WIDGET_DEF || 'percRichText';
const ASSET_CONTENT_ID = ASSET_ID.split('-').pop();

const REST_HEADERS = { Accept: 'application/json', 'perc-version': '1.0' };

async function switchCommunity(page: Page) {
  // Defensive: a directory user's session can land on the system community (1) instead of Default (10),
  // which caps workflow assignment at Reader. The POST may not return 200 for non-admins, so the
  // functional assertions below (checkout/assignment, criteria) are what actually verify the outcome.
  await page.request
    .post(`${BASE_URL}/Rhythmyx/services/communities/switch/Default`, { headers: REST_HEADERS })
    .catch(() => undefined);
}

async function loginAndSwitch(page: Page) {
  await loginAsLdapUser(page);
  await switchCommunity(page);
}

async function checkOut(page: Page, id: string) {
  const res = await page.request.get(`${BASE_URL}/Rhythmyx/services/itemmanagement/workflow/checkOut/${id}`, {
    headers: REST_HEADERS,
  });
  expect(res.status(), `checkOut ${id}`).toBe(200);
  return (await res.json()).ItemUserInfo;
}

async function checkIn(page: Page, id: string) {
  const res = await page.request.get(`${BASE_URL}/Rhythmyx/services/itemmanagement/workflow/checkIn/${id}`, {
    headers: REST_HEADERS,
  });
  expect(res.status(), `checkIn ${id}`).toBe(200);
}

async function contentEditCriteria(page: Page, body: Record<string, unknown>) {
  return page.request.post(`${BASE_URL}/Rhythmyx/services/assetmanagement/asset/contentEditCriteria`, {
    headers: REST_HEADERS,
    data: { AssetEditUrlRequest: body },
  });
}

test.describe.serial('Bug 586: LDAP user widget editing (no 7410)', () => {
  test.setTimeout(420_000);
  test.skip(!LDAP_PASSWORD, 'LDAP_PASSWORD is not set (see header comment / .env.example)');

  test('LDAP user can sign in with the LDAP password', async ({ page }) => {
    await loginAsLdapUser(page);
    await page.goto(`${BASE_URL}/cm/app/?view=dash`);
    await expect(page.getByText(`Welcome, ${LDAP_USERNAME}`)).toBeVisible({ timeout: 90_000 });
    await expect(page).not.toHaveTitle(/error/i);
  });

  test('LDAP user with a wrong password is rejected', async ({ page }) => {
    await page.goto(`${BASE_URL}/Rhythmyx/login`);
    await page.fill('input[name="j_username"]', LDAP_USERNAME);
    await page.fill('input[name="j_password"]', 'WrongLdapPassword@123');
    await page.click('button[type="submit"]');
    await page.waitForTimeout(3_000);
    expect(page.url(), 'still on a login page after a bad LDAP password').toContain('login');
    await expect(page.locator('input[name="j_username"]')).toBeVisible();
    await expect(page.getByText(`Welcome, ${LDAP_USERNAME}`)).toHaveCount(0);
  });

  test('LDAP role reaches the session (asset checkout is Assignee)', async ({ page }) => {
    await loginAndSwitch(page);
    const info = await checkOut(page, ASSET_ID);
    expect(info.assignmentType, 'assignment type for the LDAP user on the asset').toBe('Assignee');
    expect(info.checkOutUser, 'asset checked out to the LDAP user').toBe(LDAP_USERNAME);
  });

  test('populated widget criteria returns the edit URL (no 7410)', async ({ page }) => {
    await loginAndSwitch(page);
    await checkOut(page, ASSET_ID);
    const res = await contentEditCriteria(page, {
      type: 'page',
      parentId: PAGE_ID,
      assetId: ASSET_ID,
      widgetId: WIDGET_ID,
      widgetDefinition: WIDGET_DEF,
    });
    const text = await res.text();
    expect(res.status(), `populated criteria: ${text.slice(0, 300)}`).toBe(200);
    expect(text).not.toContain('7410');
    const criteria = JSON.parse(text).ContentEditCriteria;
    expect(criteria.url).toContain(`sys_contentid=${ASSET_CONTENT_ID}`);
  });

  test('empty widget criteria returns a create URL (no 7410)', async ({ page }) => {
    await loginAndSwitch(page);
    const res = await contentEditCriteria(page, {
      type: 'page',
      parentId: COPY_PAGE_ID,
      widgetId: EMPTY_WIDGET_ID,
      widgetDefinition: EMPTY_WIDGET_DEF,
    });
    const text = await res.text();
    expect(res.status(), `empty criteria: ${text.slice(0, 300)}`).toBe(200);
    expect(text).not.toContain('7410');
    const criteria = JSON.parse(text).ContentEditCriteria;
    expect(criteria.url).toContain('sys_command=edit');
    expect(criteria.workflowId, 'create criteria carries a workflow id').toBeDefined();
  });

  test('editor opens and the populated widget edit dialog works in the UI', async ({ page }) => {
    await loginAndSwitch(page);
    const path = '/Sites/cmstesting.intsof.com/mayank/issue586-custom-wf/issue586-qa-new.html';
    await page.goto(
      `${BASE_URL}/cm/app/?view=editor&site=cmstesting.intsof.com&mode=edit&id=${PAGE_ID}` +
        `&name=issue586-qa-new.html&path=${encodeURIComponent(path)}&pathType=page`,
    );
    await expect(page.getByText(`Welcome, ${LDAP_USERNAME}`)).toBeVisible({ timeout: 90_000 });
    await expect(widgetOnPage(page, WIDGET_DEF)).toBeVisible({ timeout: 60_000 });
    await expect(page.getByText(/not authorized to edit the page/i)).toHaveCount(0);

    // The Accordion widget edits rich text (no text input in the dialog frame), so click the
    // pencil icon directly instead of the shared helper that waits for a text input.
    await openContentTab(page);
    await widgetOnPage(page, WIDGET_DEF).click();
    await editorFrame(page).locator('img[title="Edit local content"]').first().click();
    const dialogFrame = page.frameLocator('iframe#edit-widget-content-frame');
    await expect(dialogFrame.locator('body')).toContainText('Edit', { timeout: 60_000 });
    const dialogSrc = await page.locator('#edit-widget-content-frame').getAttribute('src');
    expect(dialogSrc).toContain(`sys_contentid=${ASSET_CONTENT_ID}`);
    expect(await page.content()).not.toContain('7410');
    await page.screenshot({ path: 'screenshots/bug-586-ldap-widget-editor.png' });

    // Close the dialog without saving, then leave the items checked in.
    await page.locator('.ui-dialog:visible', { hasText: 'Edit Widget Content' }).getByRole('button', { name: 'Cancel' }).click();
    await expect(page.locator('.ui-dialog:visible', { hasText: 'Edit Widget Content' })).toBeHidden({ timeout: 30_000 });
    await checkIn(page, ASSET_ID).catch(() => undefined);
    await checkIn(page, PAGE_ID).catch(() => undefined);
  });
});
