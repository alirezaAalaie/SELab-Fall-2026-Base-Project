import { expect, test } from '@playwright/test';

test.describe('Announcement CRUD persistence (real backend + PostgreSQL)', () => {
  test('instructor can create, read, update, and delete an announcement with reload persistence', async ({ page }) => {
    const suffix = `${Date.now()}-${Math.floor(Math.random() * 10000)}`;
    const createdTitle = `E2E-Title-${suffix}`;
    const createdBody = `E2E announcement body ${suffix}`;
    const updatedTitle = `E2E-Updated-${suffix}`;
    const updatedBody = `E2E updated announcement body ${suffix}`;

    // 1. Open app (redirects to #/courses) and wait for demo user selector to populate.
    await page.goto('/');
    const userSelect = page.locator('#demo-user');
    await expect(userSelect).toBeVisible();
    await expect(userSelect.locator('option').first()).toBeAttached();

    // 2. Select an instructor user if not already selected.
    const selectedText = await userSelect.locator('option:checked').textContent();
    if (!selectedText || !selectedText.includes('استاد')) {
      const instructorOption = userSelect.locator('option', { hasText: 'استاد' }).first();
      await expect(instructorOption).toBeAttached();
      const instructorValue = await instructorOption.getAttribute('value');
      if (!instructorValue) {
        throw new Error('Instructor option is missing a value attribute');
      }
      await userSelect.selectOption(instructorValue);
    }

    await expect(page).toHaveURL(/#\/courses$/);

    // 3. Open the first available course.
    const firstCourseLink = page.locator('a[href^="#/courses/"]').first();
    await expect(firstCourseLink).toBeVisible();
    await firstCourseLink.click();
    await expect(page).toHaveURL(/#\/courses\/\d+$/);

    // 4. Create announcement.
    const titleInput = page.getByTestId('announcement-title-input');
    const bodyInput = page.getByTestId('announcement-body-input');
    const submitBtn = page.getByTestId('announcement-submit-btn');

    await expect(titleInput).toBeVisible();
    await titleInput.fill(createdTitle);
    await bodyInput.fill(createdBody);
    await submitBtn.click();

    // 5. Read announcement and verify persistence across reload.
    const createdItem = page.getByTestId('announcement-item').filter({ hasText: createdTitle });
    await expect(createdItem).toBeVisible();
    await expect(createdItem).toContainText(createdBody);

    await page.reload();
    const persistedCreatedItem = page.getByTestId('announcement-item').filter({ hasText: createdTitle });
    await expect(persistedCreatedItem).toBeVisible();
    await expect(persistedCreatedItem).toContainText(createdBody);

    // 6. Update announcement and verify persistence across reload.
    await persistedCreatedItem.getByTestId('announcement-edit-btn').click();
    const editTitleInput = page.getByTestId('announcement-edit-title');
    await expect(editTitleInput).toHaveValue(createdTitle);
    await editTitleInput.fill(updatedTitle);
    await page.getByTestId('announcement-edit-body').fill(updatedBody);
    await page.getByTestId('announcement-save-btn').click();

    const updatedItem = page.getByTestId('announcement-item').filter({ hasText: updatedTitle });
    await expect(updatedItem).toBeVisible();
    await expect(updatedItem).toContainText(updatedBody);
    await expect(page.getByTestId('announcement-item').filter({ hasText: createdTitle })).toHaveCount(0);

    await page.reload();
    const persistedUpdatedItem = page.getByTestId('announcement-item').filter({ hasText: updatedTitle });
    await expect(persistedUpdatedItem).toBeVisible();
    await expect(persistedUpdatedItem).toContainText(updatedBody);

    // 7. Delete announcement and verify persistence across reload.
    await persistedUpdatedItem.getByTestId('announcement-delete-btn').click();
    await expect(page.getByTestId('announcement-item').filter({ hasText: updatedTitle })).toHaveCount(0);

    await page.reload();
    await expect(page.getByTestId('announcement-title-input')).toBeVisible();
    await expect(page.getByTestId('announcement-item').filter({ hasText: updatedTitle })).toHaveCount(0);
  });
});
