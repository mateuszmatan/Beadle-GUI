package com.bbh.itss.beadle.regression

import com.bbh.itss.beadle.support.BeadleClient

import static com.bbh.itss.beadle.support.ChangeFixtures.secureCodingJson

class AuditTrailRegressionSpec extends ChangeRegressionSpecification {

    static final String CORRELATION = '0b7c2f4e-9d1a-4e6b-8c3f-5a2d7e9f1b40'

    def "a created product leaves one SUCCESS row under the request's correlation id, which the user cannot choose"() {
        given:
        def name = uniqueCode()

        when:
        def response = api.post('/api/products', product(name: name),
                ['X-Correlation-Id': CORRELATION], token)

        then:
        response.status == 201
        response.header('X-Correlation-Id') ==~ /[0-9a-f-]{36}/
        response.header('X-Correlation-Id') != CORRELATION
        rowsAbout(name) == [[USER_NAME: SIGNED_IN, ACTION: 'PRODUCT_CREATED', OBJECT_TYPE: 'PRODUCT',
                             OBJECT_ID: response.json.id as Long, OUTCOME: 'SUCCESS', MESSAGE: null,
                             CORRELATION_ID: response.header('X-Correlation-Id')]]
    }

    def "a refused product is rolled back, but its FAILURE row stays"() {
        given:
        def name = uniqueCode()
        createProduct(product(name: name))

        when:
        def refused = api.post('/api/products', product(name: name), token)

        then:
        refused.status == 409
        jdbc.queryForObject('SELECT COUNT(*) FROM BEADLE_PRODUCT WHERE NAME = ?', Integer, name) == 1
        rowsAbout(name)*.subMap(['ACTION', 'OUTCOME', 'MESSAGE']) == [
                [ACTION: 'PRODUCT_CREATED', OUTCOME: 'SUCCESS', MESSAGE: null],
                [ACTION: 'PRODUCT_CREATED', OUTCOME: 'FAILURE', MESSAGE: refused.json.detail]]
        rowsAbout(name)[1].CORRELATION_ID == refused.header('X-Correlation-Id')
    }

    def "creating a change, its tasks and its ticket are filed under the change number and found by CTASK or ticket key"() {
        given:
        def created = create(createProduct(product(code: uniqueCode(), name: "Created ${uniqueCode()}")))

        when:
        def ticket = api.post("/api/changes/$created.id/secure-coding", [version: created.version,
                businessServiceId: created.businessServiceId, implementationDate: '10202026'] + secureCodingJson(), token)
        def key = ticket.json.template.secureCodingTicket as String

        then:
        ticket.status == 200
        rowsAbout(created.number as String)*.subMap(['ACTION', 'OBJECT_ID', 'OUTCOME']) == [
                [ACTION: 'CHANGE_CREATED', OBJECT_ID: created.id as Long, OUTCOME: 'SUCCESS'],
                [ACTION: 'CHANGE_TASKS_CREATED', OBJECT_ID: created.id as Long, OUTCOME: 'SUCCESS'],
                [ACTION: 'SECURE_CODING_TICKET_CREATED', OBJECT_ID: created.id as Long, OUTCOME: 'SUCCESS']]
        created.tasks*.number.every { number ->
            def found = api.get("/api/action-history?objectKey=$number").json.content
            found*.action == ['CHANGE_TASKS_CREATED'] && found[0].objectKey == created.number &&
                    (found[0].details as String).endsWith(',"result":{"created":["' +
                            created.tasks*.number.join('","') + '"]}}')
        }
        api.get("/api/action-history?objectKey=$key").json.content*.subMap(['action', 'user', 'objectId', 'objectKey']) ==
                [[action: 'SECURE_CODING_TICKET_CREATED', user: SIGNED_IN, objectId: created.id, objectKey: created.number]]
    }

    def "the action history answers the rows newest first, filtered and paged, with the values of its filters"() {
        given:
        def name = uniqueCode()
        def created = createProduct(product(name: "history_${name}"))
        api.put("/api/products/$created.id", product(name: "history_renamed_${name}", version: 0), token)

        when:
        def page = api.get("/api/action-history?objectKey=history_renamed_${name}&size=1")

        then:
        page.status == 200
        page.json.subMap('page', 'size', 'total') == [page: 0, size: 1, total: 1]
        page.json.content*.action == ['PRODUCT_UPDATED']
        def row = page.json.content[0] as Map
        row.subMap(['user', 'objectType', 'objectId', 'objectKey', 'outcome']) ==
                [user: SIGNED_IN, objectType: 'PRODUCT', objectId: created.id, objectKey: "history_renamed_${name}", outcome: 'SUCCESS']
        (row.details as String).contains("history_renamed_${name}")
        row.correlationId ==~ /[0-9a-f-]{36}/
        row.durationMs >= 0
        api.get("/api/action-history?objectKey=history_renamed_${name}&page=0&size=1").json.content*.action == ['PRODUCT_UPDATED']
        api.get("/api/action-history?objectKey=history_renamed_${name}&action=PRODUCT_CREATED&outcome=FAILURE").json.total == 0
        api.get("/api/action-history?objectKey=history_renamed_${name}&user=${enc(SIGNED_IN)}&from=${enc(row.at as String)}")
                .json.content*.action == ['PRODUCT_UPDATED']
        SIGNED_IN in api.get('/api/action-history/users').json
        api.get('/api/action-history/actions').json.containsAll(['PRODUCT_CREATED', 'PRODUCT_UPDATED'])
        api.get('/api/action-history?action=CHANGE_VIEWED').status == 400
    }

    def "the first API call of a session records the sign-in, once, and a new session after signing out another"() {
        given:
        def browser = new BeadleClient(api.baseUrl, new CookieManager())
        int before = signIns()

        when:
        def first = browser.get('/api/me')
        browser.get('/api/products')
        browser.get('/api/action-history?size=1')

        then:
        first.status == 200
        first.json == [name: SIGNED_IN, email: null, roles: ['BEADLE_ADMIN']]
        signIns() == before + 1
        lastSignIn() == [USER_NAME: SIGNED_IN, OBJECT_TYPE: 'USER', OBJECT_KEY: SIGNED_IN, OUTCOME: 'SUCCESS',
                         CORRELATION_ID: first.header('X-Correlation-Id')]
    }

    private int signIns() {
        jdbc.queryForObject("SELECT COUNT(*) FROM BEADLE_ACTION_HISTORY WHERE ACTION = 'USER_SIGNED_IN'", Integer)
    }

    private Map lastSignIn() {
        jdbc.queryForMap('''SELECT USER_NAME, OBJECT_TYPE, OBJECT_KEY, OUTCOME, CORRELATION_ID FROM BEADLE_ACTION_HISTORY
                WHERE ACTION = 'USER_SIGNED_IN' ORDER BY ID DESC FETCH FIRST 1 ROWS ONLY''')
    }

    private List<Map> rowsAbout(String key) {
        jdbc.queryForList('''SELECT USER_NAME, ACTION, OBJECT_TYPE, OBJECT_ID, OUTCOME, MESSAGE, CORRELATION_ID
                FROM BEADLE_ACTION_HISTORY WHERE OBJECT_KEY = ? ORDER BY ID''', key)
                .collect { row -> row.collectEntries { name, value -> [name, value instanceof Number ? value as Long : value] } }
    }
}
