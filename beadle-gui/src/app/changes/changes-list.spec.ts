import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { MY_BUSINESS_SERVICE_KEY } from '../business-services/my-business-service';
import {
  changeSchedule,
  changeTask,
  changeUpdate,
  productionChange,
} from '../testing/change-fixtures';
import {
  buttonOf,
  choose,
  gridCell,
  gridColumn,
  gridFilter,
  gridHeaders,
  gridRows,
  selectOf,
  sortBy,
  text,
} from '../testing/dom';
import { businessService } from '../testing/fixtures';
import { ProductionChange } from './change-api';
import { ChangeFilters, ChangesList, changeRow, matches } from './changes-list';
import {signal} from '@angular/core';
import {SignedInUser} from '../core/models';
import {CurrentUserService} from '../core/current-user.service';

const zoneNote = `Times are in your time zone, ${Intl.DateTimeFormat().resolvedOptions().timeZone}.`;

const certScanner = productionChange();
const payments = productionChange({
  id: 8,
  number: 'CHG0012346',
  productName: 'Payments Hub',
  fixVersion: 'PAY 1.0',
  state: 'CLOSED',
  schedule: changeSchedule({
    installationStart: '2026-09-01T12:00:00Z',
    installationEnd: '2026-09-01T13:00:00Z',
  }),
  tasks: [
    changeTask({ state: 'CLOSED' }),
    changeTask({ number: 'CTASK0020002', state: 'CANCELED' }),
  ],
  createdAt: '2026-08-30T09:00:00Z',
});
const draft = productionChange({
  id: 9,
  number: 'CHG0012347',
  fixVersion: 'CERT 4.3',
  state: 'DRAFT',
  schedule: changeSchedule({
    installationStart: '2026-11-01T12:00:00Z',
    installationEnd: '2026-11-01T13:00:00Z',
  }),
  tasks: [changeTask(), changeTask({ number: null })],
  createdAt: '2026-10-08T08:00:00Z',
});

const noFilters: ChangeFilters = {
  number: '',
  product: '',
  fixVersion: '',
  state: 'ALL',
  installation: '',
  shortDescription: '',
};

describe('the rows of the changes table', () => {
  const row = (change: ProductionChange) => changeRow(change, 3);
  const rows = [certScanner, payments, draft].map(row);
  const numbers = (list: { change: ProductionChange }[]) => list.map((row) => row.change.number);

  it('counts the tasks that are not canceled and names the state', () => {
    expect(row(payments)).toMatchObject({ open: false, state: 'Closed', tasks: 1 });
    expect(row(draft)).toMatchObject({ open: true, state: 'Draft', tasks: 2 });
  });

  it('lets the business service edit an open change unless its last update still waits for ProTech', () => {
    expect(row(draft).editable).toBe(true);
    expect(row(payments).editable).toBe(false);
    expect(row({ ...draft, update: changeUpdate() }).editable).toBe(false);
    expect(row({ ...draft, update: changeUpdate({ status: 'NOT_APPLIED' }) }).editable).toBe(true);
    expect(changeRow(draft, 5).editable).toBe(false);
    expect(changeRow(draft, null).editable).toBe(false);
  });

  it('filters by every column, the state by stage or by being open', () => {
    const filtered = (filters: Partial<ChangeFilters>) =>
      numbers(rows.filter((row) => matches(row, { ...noFilters, ...filters })));

    expect(filtered({})).toEqual(['CHG0012345', 'CHG0012346', 'CHG0012347']);
    expect(filtered({ state: 'OPEN' })).toEqual(['CHG0012345', 'CHG0012347']);
    expect(filtered({ state: 'CLOSED' })).toEqual(['CHG0012346']);
    expect(filtered({ product: ' PAY ' })).toEqual(['CHG0012346']);
    expect(filtered({ fixVersion: '4.3' })).toEqual(['CHG0012347']);
    expect(filtered({ number: '2345' })).toEqual(['CHG0012345']);
    expect(filtered({ installation: 'nov' })).toEqual(['CHG0012347']);
    expect(filtered({ shortDescription: 'nothing like it' })).toEqual([]);
  });
});

describe('ChangesList', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<ChangesList>;

  const page = () => fixture.nativeElement as HTMLElement;
  const shownNumbers = () => gridColumn(page(), 'number');
  const cells = (row: HTMLElement, ...columns: string[]) =>
    columns.map((column) => text(gridCell(row, column)));

  async function settle() {
    TestBed.tick();
    await new Promise((resolve) => setTimeout(resolve));
    TestBed.tick();
    fixture.detectChanges();
  }

  async function open(businessServiceId: string | null) {
    if (businessServiceId === null) {
      localStorage.removeItem(MY_BUSINESS_SERVICE_KEY);
    } else {
      localStorage.setItem(MY_BUSINESS_SERVICE_KEY, businessServiceId);
    }
    const currentUserMock = {
      hasAny: () => true
    };
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]), {provide: CurrentUserService, useValue: currentUserMock}],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ChangesList);
    await settle();
    http.expectOne('/api/changes/integrations').flush({
      jiraConnected: true,
      proTechConnected: false,
      cyberTrackConnected: true,
      internalReachable: true,
      proTechReachable: true,
    });
    http
      .expectOne('/api/business-services')
      .flush([businessService(), businessService({ id: 5, name: 'Fund Services' })]);
    await settle();
  }

  async function pick(select: HTMLSelectElement, option: string) {
    choose(select, option);
    await settle();
  }

  const chooseBusinessService = (option: string) =>
    pick(selectOf(page(), 'Your business service'), option);
  const state = (option: string) => pick(gridFilter(page(), 'state'), option);

  async function filter(label: string, value: string) {
    const input = gridFilter(page(), label);
    input.value = value;
    input.dispatchEvent(new Event('input'));
    await settle();
  }

  async function sort(column: string, clicks = 1) {
    for (let click = 0; click < clicks; click++) {
      await sortBy(page(), column);
    }
    return shownNumbers();
  }

  async function listed() {
    await open('3');
    http.expectOne('/api/changes?businessServiceId=3').flush([certScanner, payments, draft]);
    await settle();
  }

  afterEach(() => {
    http.verify();
    localStorage.removeItem(MY_BUSINESS_SERVICE_KEY);
  });

  it('asks for the business service first and remembers the one chosen', async () => {
    await open(null);

    expect(text(page().querySelector('h1'))).toBe('Changes');
    expect(text(page().querySelector('.empty-state h3'))).toBe(
      'Choose your business service to see its ProTech changes',
    );
    expect(page().querySelector('beadle-grid')).toBeNull();
    expect(text(page().querySelector('beadle-integration-note'))).toContain(
      'ProTech is not connected yet',
    );

    await chooseBusinessService('Fund Services');
    expect(localStorage.getItem(MY_BUSINESS_SERVICE_KEY)).toBe('5');
    http.expectOne('/api/changes?businessServiceId=5').flush([]);
    await settle();

    expect(text(page().querySelector('.empty-state h3'))).toBe(
      'No changes for Fund Services yet',
    );
    expect(page().querySelector('.empty-state a')?.getAttribute('href')).toBe('/new-change');
    expect(text(page().querySelector('.empty-state a'))).toBe('Create change');
    expect(text(page().querySelector('.page-header .btn-primary'))).toBe('Create change');
    expect(page().querySelector('beadle-grid')?.closest('section')?.hidden).toBe(true);
  });

  it('lists the changes of the remembered business service with their state, tasks and an edit link when open', async () => {
    await listed();

    expect(text(selectOf(page(), 'Your business service').selectedOptions[0])).toBe(
      'Corporate Technology',
    );
    expect(gridHeaders(page())).toEqual([
      'Change number',
      'Product',
      'Fix Version',
      'State',
      'Installation',
      'Short description',
      'Change tasks',
      'Created',
      '',
    ]);
    const [first, second] = gridRows(page());
    expect(
      cells(
        first,
        'number',
        'product',
        'fixVersion',
        'state',
        'installation',
        'shortDescription',
        'tasks',
      ),
    ).toEqual([
      'CHG0012345',
      'CertScanner',
      'CERT 4.2',
      'Primary ApprovalWaiting for the Level 1 manager',
      expect.stringContaining('10 Oct 2026'),
      'CertScanner CERT 4.2: Expiry alerts',
      '1',
    ]);
    expect(text(gridCell(first, 'actions'))).toBe('Edit change');
    expect(text(gridCell(second, 'state'))).toBe('ClosedCompleted');
    expect(text(gridCell(second, 'actions'))).toBe('');
    expect(gridCell(first, 'number').querySelector('a')?.getAttribute('href')).toBe('/changes/7');
    expect(text(page().querySelector('.shown'))).toBe('3 of 3 changes');
    expect(
      [...page().querySelectorAll<HTMLAnchorElement>('a[aria-label^="Edit "]')].map((link) =>
        link.getAttribute('href'),
      ),
    ).toEqual(['/changes/7/edit', '/changes/9/edit']);
    expect(page().querySelector('a[aria-label="Edit CHG0012346"]')).toBeNull();
    expect(text(page().querySelector('.list h2'))).toBe('Changes of Corporate Technology');
    expect(text(page().querySelector('.zone'))).toBe(
      'Select a change to see where it is in its workflow and what it needs next. ' +
        `Fix Version is the Jira release the change delivers. ${zoneNote}`,
    );
    expect(text(page().querySelector('beadle-integration-note'))).not.toContain(
      'Jira is not connected',
    );

    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    gridCell(second, 'product').click();
    await settle();
    expect(navigate).toHaveBeenCalledWith(['/changes', 8]);
  });

  it('filters the table in its header by the text of a column or the state', async () => {
    await listed();

    await filter('product', 'pay');
    expect(shownNumbers()).toEqual(['CHG0012346']);
    expect(text(page().querySelector('.shown'))).toBe('1 of 3 changes');
    await filter('product', '');

    await state('Open');
    expect(shownNumbers()).toEqual(['CHG0012345', 'CHG0012347']);
    await state('Closed');
    expect(shownNumbers()).toEqual(['CHG0012346']);
    await filter('change', '2345');
    expect(gridRows(page())).toEqual([]);
    expect(text(page().querySelector('.beadle-grid-empty'))).toBe('No change matches the filters.');
    await filter('change', '');
    await state('All');
    await filter('Fix Version', '4.3');
    expect(shownNumbers()).toEqual(['CHG0012347']);
    await filter('Fix Version', '');
    await filter('installation', 'nov');
    expect(shownNumbers()).toEqual(['CHG0012347']);
    await filter('installation', '');
    await filter('short description', 'nothing like it');
    expect(gridRows(page())).toEqual([]);
  });

  it('sorts in the header the state by the workflow and the installation and create by time', async () => {
    await listed();

    expect(await sort('state')).toEqual(['CHG0012347', 'CHG0012345', 'CHG0012346']);
    expect(await sort('state')).toEqual(['CHG0012346', 'CHG0012345', 'CHG0012347']);
    expect(await sort('state')).toEqual(['CHG0012345', 'CHG0012346', 'CHG0012347']);
    expect(await sort('created', 2)).toEqual(['CHG0012347', 'CHG0012345', 'CHG0012346']);
    expect(await sort('product', 2)).toEqual(['CHG0012346', 'CHG0012345', 'CHG0012347']);
    expect(await sort('installation')).toEqual(['CHG0012346', 'CHG0012345', 'CHG0012347']);
  });

  it('keeps the sort when the business service changes', async () => {
    await listed();
    const installation = () =>
      page().querySelector('.ag-header-cell[col-id="installation"]')?.getAttribute('aria-sort');

    await sort('installation');
    await chooseBusinessService('Fund Services');
    http.expectOne('/api/changes?businessServiceId=5').flush([certScanner, payments, draft]);
    await settle();

    expect(installation()).toBe('ascending');
    expect(shownNumbers()).toEqual(['CHG0012346', 'CHG0012345', 'CHG0012347']);
    expect(await sort('installation')).toEqual(['CHG0012347', 'CHG0012345', 'CHG0012346']);
    expect(installation()).toBe('descending');
  });

  it('says when ProTech could not be reached and the table shows what Beadle last read', async () => {
    await open('3');
    http
      .expectOne('/api/changes?businessServiceId=3')
      .flush([
        payments,
        productionChange({ syncProblem: 'ProTech could not be reached: timed out.' }),
        { ...draft, syncProblem: 'ProTech could not be reached: timed out.' },
      ]);
    await settle();

    expect(text(page().querySelector('.banner[role="status"] span'))).toBe(
      'ProTech could not be reached: timed out. The table shows what Beadle last read from ProTech. ' +
        'Try again in a moment. If the problem persists, contact the Beadle administrator.',
    );

    buttonOf(page(), 'Try again').click();
    await settle();
    http.expectOne('/api/changes?businessServiceId=3').flush([payments, productionChange()]);
    await settle();
    expect(page().querySelector('.banner[role="status"]')).toBeNull();
  });

  it('says when the last update of a change still waits for ProTech instead of offering to edit it', async () => {
    await open('3');
    http
      .expectOne('/api/changes?businessServiceId=3')
      .flush([{ ...draft, update: changeUpdate() }]);
    await settle();

    const pending = gridCell(gridRows(page())[0], 'actions').querySelector('.pending');
    expect(text(pending)).toBe('Update pending');
    expect(pending?.getAttribute('title')).toBe(
      'The last update is still waiting for ProTech; change it again once ProTech has applied it',
    );
    expect(page().querySelector('a[aria-label="Edit CHG0012347"]')).toBeNull();
  });

  it('names each change ProTech does not hold', async () => {
    await open('3');
    http
      .expectOne('/api/changes?businessServiceId=3')
      .flush([
        { ...payments, syncProblem: 'ProTech has no change CHG0012346.' },
        productionChange(),
        { ...draft, syncProblem: 'ProTech has no change CHG0012347.' },
      ]);
    await settle();

    expect(text(page().querySelector('.banner[role="status"] span'))).toBe(
      'ProTech has no change CHG0012346. ProTech has no change CHG0012347. ' +
        'The table shows what Beadle last read from ProTech. ' +
        'Try again in a moment. If the problem persists, contact the Beadle administrator.',
    );
  });

  it('says why the changes or the business services could not be loaded', async () => {
    const currentUserMock = {
      hasAny: () => true
    };
    localStorage.setItem(MY_BUSINESS_SERVICE_KEY, '3');
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]), {provide: CurrentUserService, useValue: currentUserMock}],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ChangesList);
    await settle();
    http.expectOne('/api/changes/integrations').flush({
      jiraConnected: true,
      proTechConnected: true,
      cyberTrackConnected: true,
      internalReachable: true,
      proTechReachable: true,
    });
    http
      .expectOne('/api/business-services')
      .flush({ detail: 'Database unavailable' }, { status: 500, statusText: 'Server Error' });
    http
      .expectOne('/api/changes?businessServiceId=3')
      .flush({ detail: 'ProTech is down' }, { status: 503, statusText: 'Service Unavailable' });
    await settle();

    expect([...page().querySelectorAll('.banner > span:first-child')].map(text)).toEqual([
      'The business services could not be loaded: Database unavailable',
      'The changes could not be loaded: ProTech is down',
    ]);
    expect(page().querySelector('beadle-integration-note .banner')).toBeNull();

    const [businessServices, changes] = [...page().querySelectorAll<HTMLElement>('.banner')].map(
      (banner) => buttonOf(banner, 'Try again'),
    );
    businessServices.click();
    changes.click();
    await settle();
    http.expectOne('/api/business-services').flush([businessService()]);
    http.expectOne('/api/changes?businessServiceId=3').flush([certScanner]);
    await settle();
    expect(page().querySelector('.banner')).toBeNull();
    expect(shownNumbers()).toEqual(['CHG0012345']);
  });
});
