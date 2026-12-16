package com.bbh.itss.beadle.config

import com.bbh.itss.beadle.BeadleApplication
import com.bbh.itss.beadle.adapter.in.web.CorrelationIdFilter
import com.bbh.itss.beadle.adapter.in.web.RefusedRequests
import com.bbh.itss.beadle.adapter.in.web.ServiceTokenFilter
import com.bbh.itss.beadle.support.StandInServices
import org.springframework.boot.ApplicationContextFactory
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.boot.context.TypeExcludeFilter
import org.springframework.context.ApplicationContextInitializer
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.core.type.classreading.MetadataReader
import org.springframework.core.type.classreading.MetadataReaderFactory
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.mock.web.MockHttpSession
import org.springframework.mock.web.MockServletContext
import org.springframework.security.core.authority.AuthorityUtils
import org.springframework.security.core.context.SecurityContextImpl
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken
import org.springframework.security.oauth2.core.oidc.OidcIdToken
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser
import org.springframework.security.web.context.HttpSessionSecurityContextRepository
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.web.context.WebApplicationContext
import org.springframework.web.context.support.GenericWebApplicationContext
import spock.lang.Shared
import spock.lang.Specification

import javax.naming.Context
import javax.naming.InitialContext
import java.time.Instant

import static com.bbh.itss.beadle.support.Json.parse
import static com.bbh.itss.beadle.support.Json.toJson
import static org.springframework.http.MediaType.APPLICATION_JSON
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup

class SecurityConfigurationSpec extends Specification {

    static final String TOKEN = 'security-spec-service-token'

    @Shared
    ConfigurableApplicationContext localContext = start('local', ['--auth2.noAuth=true', '--auth2.endpoints.mock-user.enabled=true',
    '--auth2.properties.userProfile.webId=a123456', '--auth2.properties.userProfile.productPermissions=BEADLE_ADMIN'])

    @Shared
    MockMvc local = mvc(localContext)

    def cleanupSpec() {
        localContext?.close()
    }

    def "the session of a signed-in user lets the API through and /api/me names the user"() {
        when:
        def me = answer(local, get('/api/me'))

        then:
        me.status == 200
        parse(me.contentAsString) == [name: 'a123456', email: null, roles: ['BEADLE_ADMIN']]

        expect:
        parse(answer(local, get('/api/me').with(oidcLogin().idToken { it.subject('a123456') })).contentAsString) ==
                [name: 'a123456', email: null, roles: ['OIDC_USER', 'SCOPE_read']]
    }

    def "a change needs the token of the XSRF-TOKEN cookie, which Angular reads, in X-XSRF-TOKEN"() {
        given:
        def session = signedIn([sub: 'u-7', name: 'a123456'])
        def cookie = answer(local, get('/api/business-services').session(session)).getCookie('XSRF-TOKEN')
        def businessService = { "Security ${System.nanoTime()}".toString() }
        int refusedBefore = count(localContext, 'BUSINESS_SERVICE_CREATED', 'FAILURE')

        expect:
        cookie.value
        !cookie.httpOnly
        cookie.path == '/'

        when:
        def anonymous = answer(local, json(post('/api/business-services'), [name: businessService()]))
        def without = answer(local, json(post('/api/business-services'), [name: businessService()]).session(session))
        def withToken = answer(local, json(post('/api/business-services'), [name: businessService()]).session(session)
                .cookie(cookie).header('X-XSRF-TOKEN', cookie.value))

        then:
        anonymous.status == 403
        without.status == 403
        withToken.status == 201
        count(localContext, 'BUSINESS_SERVICE_CREATED', 'FAILURE') == refusedBefore + 1
        latest(localContext, 'BUSINESS_SERVICE_CREATED', 'FAILURE') == ['a123456', RefusedRequests.NO_CSRF_TOKEN]
    }

    def "the first API call of a session records the sign-in once"() {
        given:
        def jdbc = context.getBean(JdbcTemplate)
        def count = { jdbc.queryForObject("SELECT COUNT(*) FROM BEADLE_ACTION_HISTORY WHERE ACTION = 'USER_SIGNED_IN' AND USER_NAME = ?", Integer, user) }
        int before = count()

        when:
        [get('/api/me'), get('/api/business-services'), get('/api/me')].each { assert answer(mvc, it.session(session)).status == 200 }

        then:
        count() == before + 1

        where:
        context      | mvc   | session                                         | user
        localContext | local | new MockHttpSession()                           | 'a123456'
    }

    def "in both modes a callback needs the service token, is only logged without it, and keeps no session"() {
        given:
        int refusedBefore = count(context, 'CALLBACK_PROTECH', 'FAILURE')

        when:
        def refused = answer(mvc, json(post('/api/callbacks/protech'), [number: 'CHG7777777', event: 'TASK_CHANGED']))
        def taken = mvc.perform(json(post('/api/callbacks/protech'), [number: 'CHG7777777', event: 'TASK_CHANGED'])
                .header('Authorization', "Bearer $TOKEN")).andReturn()
        def health = mvc.perform(get(path)).andReturn()

        then:
        refused.status == 401
        parse(refused.contentAsString).detail == ServiceTokenFilter.DETAIL
        count(context, 'CALLBACK_PROTECH', 'FAILURE') == refusedBefore
        taken.response.status == 202
        taken.request.getSession(false) == null
        health.response.status == 200
        health.request.getSession(false) == null

        where:
        context      | mvc   | path
        localContext  | local  | '/actuator/health'
        localContext | local | '/actuator/health/liveness'
    }

    /** The user and the message of the latest row of the action with that outcome. */
    private static List<String> latest(ConfigurableApplicationContext context, String action, String outcome) {
        context.getBean(JdbcTemplate).queryForList('''SELECT USER_NAME, MESSAGE FROM BEADLE_ACTION_HISTORY
                WHERE ACTION = ? AND OUTCOME = ? ORDER BY ID DESC FETCH FIRST 1 ROWS ONLY''', action, outcome)
                .collectMany { [it.USER_NAME, it.MESSAGE] }
    }

    private static int count(ConfigurableApplicationContext context, String action, String outcome) {
        context.getBean(JdbcTemplate).queryForObject(
                'SELECT COUNT(*) FROM BEADLE_ACTION_HISTORY WHERE ACTION = ? AND OUTCOME = ?', Integer, action, outcome)
    }

    /** Beadle on a mock servlet context, as @SpringBootTest's MOCK environment has it: MockMvc needs no server. */
    private static ConfigurableApplicationContext start(String name, List<String> arguments) {
      System.setProperty(Context.INITIAL_CONTEXT_FACTORY, 'org.apache.naming.java.javaURLContextFactory')
      System.setProperty(Context.URL_PKG_PREFIXES, 'org.apache.naming')
      def ctx = new InitialContext();
      ['java:', 'java:/comp', 'java:/comp/env', 'java:/comp/env/authservices'].each {
        try {ctx.createSubcontext(it)} catch (Exception ignore) {}
      }
      ctx.rebind('java:/comp/env/authservices/url', 'http://localhost:8088/AuthServicesV2/services/AuthServices?wsdl')
      new SpringApplicationBuilder(BeadleApplication).profiles('local')
                .logStartupInfo(false)
                .contextFactory({ type -> new GenericWebApplicationContext(new MockServletContext()) }
                        as ApplicationContextFactory)
                .initializers({ ConfigurableApplicationContext context ->
                    context.beanFactory.registerSingleton('specClasses', new SpecClasses())
                } as ApplicationContextInitializer<ConfigurableApplicationContext>)
                .run(([
                        '--beadle.demo-data=false', "--beadle.services.token=$TOKEN",
                        "--beadle.services.internal.url=$StandInServices.SHARED.url",
                        "--beadle.services.protech.url=$StandInServices.SHARED.url",
                        '--management.endpoint.health.probes.enabled=true',
                        "--DB_URL=jdbc:h2:mem:security-$name;MODE=Oracle;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1"
                ]*.toString() + arguments) as String[])
    }

    private static MockMvc mvc(ConfigurableApplicationContext context) {
        webAppContextSetup(context as WebApplicationContext)
                .addFilters(context.getBean(CorrelationIdFilter))
                .apply(springSecurity())
                .build()
    }

    private static MockHttpServletResponse answer(MockMvc mvc, MockHttpServletRequestBuilder request) {
        mvc.perform(request).andReturn().response
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, Map body) {
        request.contentType(APPLICATION_JSON).content(toJson(body))
    }

    private static MockHttpSession signedIn(Map<String, Object> claims) {
        def authorities = AuthorityUtils.createAuthorityList('BEADLE_ADMIN')
        def token = new OidcIdToken('id-token', Instant.now(), Instant.now().plusSeconds(600), claims)
        def session = new MockHttpSession()
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, new SecurityContextImpl(
                new OAuth2AuthenticationToken(new DefaultOidcUser(authorities, token), authorities, 'ping')))
        session
    }

    /** Keeps the configurations nested in other specifications out of the component scan of the application. */
    static class SpecClasses extends TypeExcludeFilter {

        @Override
        boolean match(MetadataReader reader, MetadataReaderFactory factory) {
            reader.classMetadata.className ==~ /.*(Spec|Specification)(\$.*)?/
        }
    }
}
